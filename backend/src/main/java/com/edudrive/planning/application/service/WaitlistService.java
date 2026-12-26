package com.edudrive.planning.application.service;

import static com.edudrive.booking.domain.port.StudentAccess.Permission.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.ResourceLocks;
import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import com.edudrive.planning.domain.port.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class WaitlistService {
  public record WaitInput(
      UUID studentId,
      UUID lessonTypeId,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime fromTime,
      OffsetDateTime toTime) {}

  public record FlashInput(
      UUID lessonTypeId, UUID instructorId, UUID vehicleId, OffsetDateTime startTime) {}

  private record Candidate(WaitEntry entry, LocalDate examDate) {}

  private final AdvancedPlanningRepository repository;
  private final IntegrationGateway integrations;
  private final LessonTypeService types;
  private final BookingPolicy policy;
  private final PlanningService planning;
  private final PlanningAllocations allocations;
  private final AdvancedCommands commands;
  private final ResourceLocks locks;
  private final ReadinessGateway readiness;
  private final PlanningFacts facts;
  private final Duration invitationDuration;
  private final int cohortSize;
  private final boolean shortNoticeEnabled;

  public WaitlistService(
      AdvancedPlanningRepository r,
      IntegrationGateway i,
      LessonTypeService t,
      BookingPolicy b,
      PlanningService p,
      PlanningAllocations a,
      AdvancedCommands c,
      ResourceLocks l,
      ReadinessGateway g,
      PlanningFacts f,
      @Value("${edudrive.planning.flash-invitation-duration:PT10M}") String duration,
      @Value("${edudrive.planning.flash-cohort-size:5}") int cohortSize,
      @Value("${edudrive.planning.flash-short-notice-enabled:true}") boolean shortNoticeEnabled) {
    repository = r;
    integrations = i;
    types = t;
    policy = b;
    planning = p;
    allocations = a;
    commands = c;
    locks = l;
    readiness = g;
    facts = f;
    invitationDuration = Duration.parse(duration);
    this.cohortSize = cohortSize;
    this.shortNoticeEnabled = shortNoticeEnabled;
    if (cohortSize < 1 || cohortSize > 100)
      throw new IllegalArgumentException("Une cohorte contient de 1 à 100 élèves.");
    if (invitationDuration.compareTo(Duration.ofMinutes(1)) < 0
        || invitationDuration.compareTo(Duration.ofHours(1)) > 0)
      throw new IllegalArgumentException("Invitation flash : de 1 minute à 1 heure.");
  }

  public WaitEntry join(UUID actor, UUID command, WaitInput d) {
    if (d == null || d.studentId() == null || d.lessonTypeId() == null)
      throw BookingException.invalid("Élève et type obligatoires.");
    integrations.permit(actor, REQUEST_LESSON, d.studentId(), null);
    UUID id =
        commands.execute(
            actor,
            command,
            "WAIT_JOIN",
            d,
            () -> {
              if (d.fromTime() == null
                  || d.toTime() == null
                  || !d.toTime().isAfter(d.fromTime())
                  || !d.fromTime().isAfter(policy.now())
                  || Duration.between(d.fromTime(), d.toTime()).compareTo(Duration.ofDays(31)) > 0)
                throw BookingException.invalid(
                    "La fenêtre d'attente doit être future et limitée à 31 jours.");
              var type = types.require(d.lessonTypeId());
              integrations
                  .students()
                  .requireEligibleStudent(actor, d.studentId(), type.getLicenseCategory());
              if (Duration.between(d.fromTime(), d.toTime()).toMinutes()
                  < type.getDurationMinutes())
                throw BookingException.invalid("Fenêtre plus courte que la leçon.");
              UUID created = UUID.randomUUID();
              repository.insert(
                  new WaitEntry(
                      created,
                      d.studentId(),
                      d.lessonTypeId(),
                      d.instructorId(),
                      d.vehicleId(),
                      d.fromTime(),
                      d.toTime(),
                      policy.now(),
                      "ACTIVE"));
              facts.record(created, "WaitlistJoined", 0, d.studentId(), null);
              return created;
            });
    return repository.waitEntry(id).orElseThrow();
  }

  @Transactional(readOnly = true)
  public List<WaitEntry> list(UUID actor, UUID student) {
    if (student == null) integrations.permit(actor, SCHEDULE_LESSON, null, null);
    else integrations.permit(actor, VIEW_CALENDAR, student, null);
    return repository.waitEntries(student);
  }

  public WaitEntry cancel(UUID actor, UUID command, UUID id) {
    var initial = repository.waitEntry(id).orElseThrow(() -> BookingException.missing("Attente"));
    integrations.permit(actor, CANCEL_LESSON, initial.studentId(), null);
    commands.execute(
        actor,
        command,
        "WAIT_CANCEL",
        id,
        () -> {
          locks.lock("wait-entry:" + id);
          var entry = repository.waitEntry(id).orElseThrow();
          if (entry.status().equals("FULFILLED"))
            throw BookingException.conflict(
                "WAITLIST_FULFILLED", "Une leçon a déjà été attribuée.");
          repository.waitStatus(id, "CANCELLED");
          facts.record(id, "WaitlistCancelled", 0, entry.studentId(), null);
          return id;
        });
    return repository.waitEntry(id).orElseThrow();
  }

  public Flash publish(UUID actor, UUID command, FlashInput d) {
    integrations.permit(actor, SCHEDULE_LESSON, null, null);
    UUID id =
        commands.execute(
            actor,
            command,
            "FLASH_PUBLISH",
            d,
            () -> {
              if (!shortNoticeEnabled)
                throw BookingException.conflict(
                    "FLASH_DISABLED", "L'exception de préavis flash est désactivée.");
              if (d == null
                  || d.lessonTypeId() == null
                  || d.instructorId() == null
                  || d.vehicleId() == null
                  || d.startTime() == null
                  || !d.startTime().isAfter(policy.now())
                  || policy.meetsNotice(d.startTime()))
                throw BookingException.invalid(
                    "Un créneau flash commence dans le délai court, avant le préavis normal.");
              var type = types.require(d.lessonTypeId());
              var end = d.startTime().plusMinutes(type.getDurationMinutes());
              var now = policy.now();
              locks.resources(null, d.instructorId(), d.vehicleId());
              planning.requireAvailable(d.instructorId(), d.startTime(), end, null);
              integrations
                  .students()
                  .requireQualifiedInstructor(actor, d.instructorId(), type.getLicenseCategory());
              integrations
                  .fleet()
                  .requireEligible(d.vehicleId(), type.getLicenseCategory(), d.startTime(), end);
              if (allocations.busy("VEHICLE", d.vehicleId(), d.startTime(), end, null))
                throw BookingException.conflict("RESOURCE_BUSY", "Véhicule occupé.");
              List<Candidate> candidates = new ArrayList<>();
              for (var w : repository.waitEntries(null)) {
                if (!w.lessonTypeId().equals(d.lessonTypeId())
                    || w.fromTime().isAfter(d.startTime())
                    || w.toTime().isBefore(end)
                    || (w.instructorId() != null && !w.instructorId().equals(d.instructorId()))
                    || (w.vehicleId() != null && !w.vehicleId().equals(d.vehicleId()))) continue;
                try {
                  integrations
                      .students()
                      .requireEligibleStudent(actor, w.studentId(), type.getLicenseCategory());
                  if (allocations.busy("STUDENT", w.studentId(), d.startTime(), end, null)
                      || integrations.ledger().availableMinutes(w.studentId())
                          < type.getDurationMinutes()) continue;
                  LocalDate exam =
                      readiness.assess(w.studentId(), type.getLicenseCategory()).upcomingExamDate();
                  if (exam != null
                      && exam.isBefore(now.atZoneSameInstant(policy.zone()).toLocalDate()))
                    exam = null;
                  candidates.add(new Candidate(w, exam));
                } catch (BookingException error) {
                  if (error.getKind() != BookingException.Kind.FORBIDDEN
                      && error.getKind() != BookingException.Kind.CONFLICT) throw error;
                }
              }
              candidates.sort(
                  Comparator.comparing(
                          Candidate::examDate, Comparator.nullsLast(Comparator.naturalOrder()))
                      .thenComparing(c -> c.entry().createdAt())
                      .thenComparing(c -> c.entry().id()));
              if (candidates.isEmpty())
                throw BookingException.conflict(
                    "NO_CANDIDATE", "Aucun élève éligible dans la liste d'attente.");
              // Cohortes prioritaires ; dans chaque cohorte le premier qui confirme obtient la
              // place.
              UUID created = UUID.randomUUID();
              var expiry =
                  now.plus(
                      invitationDuration.multipliedBy(
                          (candidates.size() + cohortSize - 1) / cohortSize));
              if (expiry.isAfter(d.startTime())) expiry = d.startTime();
              var f =
                  new Flash(
                      created,
                      d.lessonTypeId(),
                      d.instructorId(),
                      d.vehicleId(),
                      d.startTime(),
                      end,
                      expiry,
                      now,
                      "OPEN",
                      null,
                      0);
              repository.insert(f);
              int rank = 0;
              for (var candidate : candidates) {
                var opens = now.plus(invitationDuration.multipliedBy(rank / cohortSize));
                if (!opens.isBefore(expiry)) break;
                var closes = opens.plus(invitationDuration);
                if (closes.isAfter(expiry)) closes = expiry;
                var w = candidate.entry();
                repository.invite(
                    new Invitation(created, w.id(), w.studentId(), ++rank, opens, closes));
                facts.record(created, "FlashInvitationScheduled", 0, w.studentId(), null);
              }
              return created;
            });
    return repository.flash(id, false).orElseThrow();
  }

  @Transactional(readOnly = true)
  public List<Flash> offers(UUID actor, UUID student) {
    integrations.permit(actor, VIEW_CALENDAR, student, null);
    return repository.flashes(student, policy.now());
  }

  public Flash cancelFlash(UUID actor, UUID command, UUID id) {
    integrations.permit(actor, SCHEDULE_LESSON, null, null);
    commands.execute(
        actor,
        command,
        "FLASH_CANCEL",
        id,
        () -> {
          var f =
              repository
                  .flash(id, true)
                  .orElseThrow(() -> BookingException.missing("Créneau flash"));
          if (f.status().equals("CLAIMED"))
            throw BookingException.conflict(
                "FLASH_CLAIMED", "La leçon attribuée doit suivre son propre cycle d'annulation.");
          repository.flashStatus(id, "CANCELLED", null);
          repository
              .invitations(id)
              .forEach(
                  i -> facts.record(id, "FlashCancelled", f.version() + 1, i.studentId(), null));
          return id;
        });
    return repository.flash(id, false).orElseThrow();
  }
}
