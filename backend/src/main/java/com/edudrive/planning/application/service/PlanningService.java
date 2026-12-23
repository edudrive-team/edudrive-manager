package com.edudrive.planning.application.service;

import static com.edudrive.planning.domain.model.InstructorPeriod.Kind.*;
import static com.edudrive.planning.domain.model.InstructorPeriod.Status.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import com.edudrive.planning.domain.model.InstructorPeriod;
import com.edudrive.planning.domain.port.InstructorPeriodRepository;
import com.edudrive.planning.domain.port.PlanningAllocations;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PlanningService {
  public record Slot(
      UUID instructorId,
      UUID vehicleId,
      UUID lessonTypeId,
      OffsetDateTime startTime,
      OffsetDateTime endTime) {}

  private final InstructorPeriodRepository periods;
  private final LessonRepository lessons;
  private final ResourceLocks locks;
  private final IntegrationGateway integrations;
  private final LessonTypeService types;
  private final BookingPolicy policy;
  private final PlanningAllocations allocations;
  private final PlanningFacts facts;

  public PlanningService(
      InstructorPeriodRepository p,
      LessonRepository l,
      ResourceLocks r,
      IntegrationGateway i,
      LessonTypeService t,
      BookingPolicy b,
      PlanningAllocations allocations,
      PlanningFacts facts) {
    periods = p;
    lessons = l;
    locks = r;
    integrations = i;
    types = t;
    policy = b;
    this.allocations = allocations;
    this.facts = facts;
  }

  public InstructorPeriod create(
      UUID actor,
      UUID instructor,
      OffsetDateTime start,
      OffsetDateTime end,
      InstructorPeriod.Kind kind,
      String reason) {
    integrations.permit(
        actor,
        kind == LEAVE
            ? StudentAccess.Permission.REQUEST_LEAVE
            : StudentAccess.Permission.MANAGE_AVAILABILITY,
        null,
        instructor);
    integrations.students().requireQualifiedInstructor(actor, instructor, null);
    locks.resources(null, instructor, null);
    var p =
        new InstructorPeriod(
            UUID.randomUUID(),
            instructor,
            start,
            end,
            kind,
            kind == LEAVE ? PENDING : APPROVED,
            reason);
    p = periods.save(p);
    if (p.status() == APPROVED) ensureBookingsRemainCovered(instructor, start, end);
    facts.record(p.id(), "InstructorPeriodCreated", 0, null, instructor);
    return p;
  }

  public InstructorPeriod update(
      UUID actor, UUID id, OffsetDateTime start, OffsetDateTime end, String reason) {
    var old = require(id);
    integrations.permit(
        actor, StudentAccess.Permission.MANAGE_AVAILABILITY, null, old.instructorId());
    locks.resources(null, old.instructorId(), null);
    old = periods.findForUpdate(id).orElseThrow();
    if (old.kind() == LEAVE || old.status() != APPROVED)
      throw BookingException.conflict(
          "INVALID_PERIOD_STATE",
          "Seule une disponibilité ou indisponibilité approuvée peut être modifiée.");
    var p =
        periods.save(
            new InstructorPeriod(id, old.instructorId(), start, end, old.kind(), APPROVED, reason));
    ensureBookingsRemainCovered(
        old.instructorId(),
        start.isBefore(old.startTime()) ? start : old.startTime(),
        end.isAfter(old.endTime()) ? end : old.endTime());
    facts.record(p.id(), "InstructorPeriodUpdated", 0, null, p.instructorId());
    return p;
  }

  public InstructorPeriod cancel(UUID actor, UUID id) {
    var p = require(id);
    integrations.permit(
        actor,
        p.kind() == LEAVE
            ? StudentAccess.Permission.APPROVE_LEAVE
            : StudentAccess.Permission.MANAGE_AVAILABILITY,
        null,
        p.instructorId());
    locks.resources(null, p.instructorId(), null);
    p = periods.findForUpdate(id).orElseThrow();
    var saved = periods.save(p.withStatus(CANCELLED));
    ensureBookingsRemainCovered(p.instructorId(), p.startTime(), p.endTime());
    facts.record(saved.id(), "InstructorPeriodChanged", 0, null, saved.instructorId());
    return saved;
  }

  public InstructorPeriod decideLeave(UUID actor, UUID id, boolean approved) {
    var p = require(id);
    integrations.permit(actor, StudentAccess.Permission.APPROVE_LEAVE, null, p.instructorId());
    locks.resources(null, p.instructorId(), null);
    p = periods.findForUpdate(id).orElseThrow();
    if (p.kind() != LEAVE)
      throw BookingException.invalid("Cette plage n'est pas une demande de congé.");
    var target = approved ? APPROVED : REJECTED;
    if (p.status() == target) return p;
    if (p.status() != PENDING)
      throw BookingException.conflict("ALREADY_DECIDED", "La demande de congé a déjà été traitée.");
    var saved = periods.save(p.withStatus(target));
    if (approved) ensureBookingsRemainCovered(p.instructorId(), p.startTime(), p.endTime());
    facts.record(saved.id(), "InstructorLeaveDecided", 0, null, saved.instructorId());
    return saved;
  }

  @Transactional(readOnly = true)
  public List<InstructorPeriod> list(
      UUID actor, OffsetDateTime start, OffsetDateTime end, UUID instructor) {
    validateRange(start, end);
    permitCalendar(actor, null, instructor);
    return periods.search(start, end, instructor);
  }

  @Transactional(readOnly = true)
  public List<Lesson> calendar(
      UUID actor,
      OffsetDateTime start,
      OffsetDateTime end,
      UUID student,
      UUID instructor,
      UUID vehicle) {
    validateRange(start, end);
    permitCalendar(actor, student, instructor);
    return lessons.search(start, end, student, instructor, vehicle);
  }

  public void permitCalendar(UUID actor, UUID student, UUID instructor) {
    integrations.permit(
        actor,
        student == null && instructor == null
            ? StudentAccess.Permission.VIEW_GLOBAL_CALENDAR
            : StudentAccess.Permission.VIEW_CALENDAR,
        student,
        instructor);
  }

  private void validateRange(OffsetDateTime start, OffsetDateTime end) {
    if (start == null
        || end == null
        || !end.isAfter(start)
        || Duration.between(start, end).compareTo(Duration.ofDays(31)) > 0)
      throw BookingException.invalid("La période doit être positive et limitée à 31 jours.");
  }

  public InstructorPeriod require(UUID id) {
    return periods.find(id).orElseThrow(() -> BookingException.missing("Plage moniteur"));
  }

  private void ensureBookingsRemainCovered(
      UUID instructor, OffsetDateTime start, OffsetDateTime end) {
    for (var reservation : allocations.instructorReservations(instructor, start, end))
      if (!covers(
          periods.search(reservation.startTime(), reservation.endTime(), instructor),
          reservation.startTime(),
          reservation.endTime()))
        throw BookingException.conflict(
            "RESERVATION_UNCOVERED",
            "Cette modification invaliderait une leçon ou une session d'examen.");
  }

  public void requireAvailable(
      UUID instructor, OffsetDateTime start, OffsetDateTime end, UUID excludedLesson) {
    if (!covers(periods.search(start, end, instructor), start, end))
      throw BookingException.conflict(
          "INSTRUCTOR_UNAVAILABLE", "Le moniteur n'est pas disponible sur toute la durée.");
    if (allocations.busy("INSTRUCTOR", instructor, start, end, excludedLesson))
      throw BookingException.conflict(
          "RESOURCE_BUSY", "Le moniteur a déjà une leçon sur cette période.");
  }

  public boolean covers(List<InstructorPeriod> windows, OffsetDateTime start, OffsetDateTime end) {
    for (var p : windows)
      if (p.status() == APPROVED
          && p.kind() != AVAILABLE
          && p.startTime().isBefore(end)
          && p.endTime().isAfter(start)) return false;
    OffsetDateTime cursor = start;
    for (var p :
        windows.stream()
            .filter(p -> p.kind() == AVAILABLE && p.status() == APPROVED)
            .sorted(Comparator.comparing(InstructorPeriod::startTime))
            .toList()) {
      if (p.startTime().isAfter(cursor)) break;
      if (p.endTime().isAfter(cursor)) cursor = p.endTime();
      if (!cursor.isBefore(end)) return true;
    }
    return false;
  }

  @Transactional(readOnly = true)
  public List<Slot> slots(
      UUID actor,
      LocalDate date,
      UUID instructor,
      UUID typeId,
      Integer duration,
      UUID student,
      UUID vehicle) {
    return calculateSlots(actor, date, instructor, typeId, duration, student, vehicle, null);
  }

  /** Réservé aux propositions d'arbitrage ; la leçon actuelle ne se bloque pas elle-même. */
  public List<Slot> reassignmentSlots(
      UUID actor,
      LocalDate date,
      UUID instructor,
      UUID typeId,
      UUID student,
      UUID vehicle,
      UUID lessonId) {
    integrations.permit(actor, StudentAccess.Permission.ARBITRATE, student, null);
    return calculateSlots(actor, date, instructor, typeId, null, student, vehicle, lessonId);
  }

  private List<Slot> calculateSlots(
      UUID actor,
      LocalDate date,
      UUID instructor,
      UUID typeId,
      Integer duration,
      UUID student,
      UUID vehicle,
      UUID excludedLesson) {
    integrations.permit(actor, StudentAccess.Permission.VIEW_TYPES, student, instructor);
    if (student != null)
      integrations.permit(actor, StudentAccess.Permission.VIEW_CALENDAR, student, null);
    var type = types.require(typeId);
    if (duration != null && duration != 30 && duration != 60 && duration != 90)
      throw BookingException.invalid("Durée invalide.");
    if (duration != null && duration != type.getDurationMinutes()) return List.of();
    OffsetDateTime dayStart = date.atStartOfDay(policy.zone()).toOffsetDateTime(),
        dayEnd = date.plusDays(1).atStartOfDay(policy.zone()).toOffsetDateTime();
    var windows = periods.search(dayStart, dayEnd.plusMinutes(90), instructor);
    var ids =
        windows.stream()
            .filter(p -> p.kind() == AVAILABLE && p.status() == APPROVED)
            .map(InstructorPeriod::instructorId)
            .distinct()
            .toList();
    List<Slot> result = new ArrayList<>();
    for (var id : ids) {
      integrations.students().requireQualifiedInstructor(actor, id, type.getLicenseCategory());
      var local = windows.stream().filter(p -> p.instructorId().equals(id)).toList();
      for (var start = dayStart; start.isBefore(dayEnd); start = start.plusMinutes(30)) {
        var end = start.plusMinutes(type.getDurationMinutes());
        if ((excludedLesson == null ? !policy.meetsNotice(start) : !start.isAfter(policy.now()))
            || !covers(local, start, end)) continue;
        final OffsetDateTime slotStart = start, slotEnd = end;
        boolean busy =
            lessons.search(start, end, null, null, null).stream()
                .anyMatch(
                    l ->
                        l.occupiesResources()
                            && !l.getId().equals(excludedLesson)
                            && (id.equals(l.getInstructorId())
                                || (student != null && student.equals(l.getStudentId()))
                                || (vehicle != null && vehicle.equals(l.getVehicleId()))));
        if (busy
            || allocations.busy("INSTRUCTOR", id, start, end, excludedLesson)
            || allocations.busy("STUDENT", student, start, end, excludedLesson)
            || allocations.busy("VEHICLE", vehicle, start, end, excludedLesson)) continue;
        if (vehicle != null)
          integrations
              .fleet()
              .requireEligible(vehicle, type.getLicenseCategory(), slotStart, slotEnd);
        result.add(new Slot(id, vehicle, typeId, start, end));
      }
    }
    return result;
  }
}
