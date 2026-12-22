package com.edudrive.planning.application.service;

import static com.edudrive.booking.domain.port.StudentAccess.Permission.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.ResourceLocks;
import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import com.edudrive.planning.domain.port.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PracticalSessionService {
  public record SessionInput(
      String licenseCategory,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      int capacity,
      String location) {}

  private final AdvancedPlanningRepository repository;
  private final IntegrationGateway integrations;
  private final PlanningService planning;
  private final ResourceLocks locks;
  private final AdvancedCommands commands;
  private final BookingPolicy policy;
  private final ReadinessGateway readiness;
  private final PlanningFacts facts;

  public PracticalSessionService(
      AdvancedPlanningRepository r,
      IntegrationGateway i,
      PlanningService p,
      ResourceLocks l,
      AdvancedCommands c,
      BookingPolicy b,
      ReadinessGateway g,
      PlanningFacts f) {
    repository = r;
    integrations = i;
    planning = p;
    locks = l;
    commands = c;
    policy = b;
    readiness = g;
    facts = f;
  }

  private Session require(UUID id, boolean lock) {
    return repository
        .session(id, lock)
        .orElseThrow(() -> BookingException.missing("Session pratique"));
  }

  private void staff(UUID actor) {
    integrations.permit(actor, SCHEDULE_LESSON, null, null);
  }

  private void validate(SessionInput d) {
    if (d == null
        || d.licenseCategory() == null
        || d.licenseCategory().isBlank()
        || d.licenseCategory().length() > 30
        || d.instructorId() == null
        || d.vehicleId() == null
        || d.startTime() == null
        || d.endTime() == null
        || !d.endTime().isAfter(d.startTime())
        || Duration.between(d.startTime(), d.endTime()).compareTo(Duration.ofHours(24)) > 0
        || d.capacity() < 1
        || d.capacity() > 30
        || d.location() == null
        || d.location().isBlank()
        || d.location().length() > 200)
      throw BookingException.invalid("Données de session invalides.");
    policy.requireNotice(d.startTime());
  }

  private void check(UUID actor, UUID id, SessionInput d) {
    integrations
        .students()
        .requireQualifiedInstructor(actor, d.instructorId(), d.licenseCategory());
    integrations
        .fleet()
        .requireEligible(d.vehicleId(), d.licenseCategory(), d.startTime(), d.endTime());
    planning.requireAvailable(d.instructorId(), d.startTime(), d.endTime(), id);
  }

  private Session model(UUID id, SessionInput d, long version) {
    return new Session(
        id,
        d.licenseCategory().trim(),
        d.instructorId(),
        d.vehicleId(),
        d.startTime(),
        d.endTime(),
        d.capacity(),
        d.location().trim(),
        "SCHEDULED",
        version);
  }

  public Session create(UUID actor, UUID command, SessionInput d) {
    staff(actor);
    UUID id =
        commands.execute(
            actor,
            command,
            "EXAM_CREATE",
            d,
            () -> {
              validate(d);
              locks.resources(null, d.instructorId(), d.vehicleId());
              UUID created = UUID.randomUUID();
              check(actor, created, d);
              repository.insert(model(created, d, 0));
              facts.record(created, "PracticalSessionCreated", 0, null, d.instructorId());
              return created;
            });
    return require(id, false);
  }

  private void scheduled(Session s) {
    if (!s.status().equals("SCHEDULED") || !s.startTime().isAfter(policy.now()))
      throw BookingException.conflict(
          "SESSION_CLOSED", "La session est annulée ou déjà commencée.");
  }

  private void version(Session s, long version) {
    if (s.version() != version)
      throw BookingException.conflict("STALE_VERSION", "Actualiser la version de la session.");
  }

  public Session update(UUID actor, UUID command, UUID id, long version, SessionInput d) {
    staff(actor);
    commands.execute(
        actor,
        command,
        "EXAM_UPDATE",
        Arrays.asList(id, version, d),
        () -> {
          var old = require(id, true);
          scheduled(old);
          version(old, version);
          validate(d);
          var active =
              repository.registrations(id).stream()
                  .filter(r -> r.status().equals("ACTIVE"))
                  .toList();
          if (active.size() > d.capacity())
            throw BookingException.conflict(
                "SESSION_FULL", "Capacité inférieure au nombre d'inscrits.");
          // Tous les verrous de ressources sont pris dans le même ordre, avant la réaffectation.
          var keys = new TreeSet<String>();
          keys.add("instructor:" + old.instructorId());
          keys.add("vehicle:" + old.vehicleId());
          keys.add("instructor:" + d.instructorId());
          keys.add("vehicle:" + d.vehicleId());
          active.forEach(r -> keys.add("student:" + r.studentId()));
          keys.forEach(locks::lock);
          check(actor, id, d);
          for (var r : active) {
            integrations
                .students()
                .requireEligibleStudent(actor, r.studentId(), d.licenseCategory());
            ready(r.studentId(), d.licenseCategory());
          }
          repository.update(model(id, d, version));
          changed(id, "PracticalSessionRescheduled", version + 1, d.instructorId(), active);
          return id;
        });
    return require(id, false);
  }

  private void changed(
      UUID id, String type, long version, UUID instructor, List<Registration> registrations) {
    facts.record(id, type, version, null, instructor);
    registrations.stream()
        .filter(r -> r.status().equals("ACTIVE"))
        .forEach(r -> facts.record(id, type, version, r.studentId(), instructor));
  }

  public Session cancel(UUID actor, UUID command, UUID id, long version) {
    staff(actor);
    commands.execute(
        actor,
        command,
        "EXAM_CANCEL",
        List.of(id, version),
        () -> {
          var s = require(id, true);
          version(s, version);
          scheduled(s);
          var registered = repository.registrations(id);
          repository.update(
              new Session(
                  s.id(),
                  s.licenseCategory(),
                  s.instructorId(),
                  s.vehicleId(),
                  s.startTime(),
                  s.endTime(),
                  s.capacity(),
                  s.location(),
                  "CANCELLED",
                  version));
          changed(id, "PracticalSessionCancelled", version + 1, s.instructorId(), registered);
          registered.stream()
              .filter(r -> r.status().equals("ACTIVE"))
              .forEach(r -> repository.cancelRegistration(r.id()));
          return id;
        });
    return require(id, false);
  }

  private void ready(UUID student, String category) {
    if (!readiness.assess(student, category).ready())
      throw BookingException.conflict(
          "STUDENT_NOT_READY", "M3 ne valide pas encore la préparation du candidat.");
  }

  public Registration register(UUID actor, UUID command, UUID session, UUID student) {
    integrations.permit(actor, REQUEST_LESSON, student, null);
    UUID id =
        commands.execute(
            actor,
            command,
            "EXAM_REGISTER",
            List.of(session, student),
            () -> {
              var s = require(session, true);
              scheduled(s);
              locks.resources(student, s.instructorId(), s.vehicleId());
              integrations.students().requireEligibleStudent(actor, student, s.licenseCategory());
              ready(student, s.licenseCategory());
              integrations
                  .fleet()
                  .requireEligible(s.vehicleId(), s.licenseCategory(), s.startTime(), s.endTime());
              planning.requireAvailable(s.instructorId(), s.startTime(), s.endTime(), s.id());
              if (repository.registrations(session).stream()
                      .filter(r -> r.status().equals("ACTIVE"))
                      .count()
                  >= s.capacity())
                throw BookingException.conflict("SESSION_FULL", "La session est complète.");
              UUID created = UUID.randomUUID();
              repository.insert(
                  new Registration(created, session, student, "ACTIVE", policy.now()));
              facts.record(
                  session, "PracticalCandidateRegistered", s.version(), student, s.instructorId());
              return created;
            });
    return repository.registration(id).orElseThrow();
  }

  public Registration cancelRegistration(UUID actor, UUID command, UUID id) {
    var registration =
        repository.registration(id).orElseThrow(() -> BookingException.missing("Inscription"));
    integrations.permit(actor, CANCEL_LESSON, registration.studentId(), null);
    commands.execute(
        actor,
        command,
        "EXAM_UNREGISTER",
        id,
        () -> {
          var s = require(registration.sessionId(), true);
          scheduled(s);
          repository.cancelRegistration(id);
          facts.record(
              s.id(),
              "PracticalCandidateCancelled",
              s.version(),
              registration.studentId(),
              s.instructorId());
          return id;
        });
    return repository.registration(id).orElseThrow();
  }

  @Transactional(readOnly = true)
  public List<Session> sessions(
      UUID actor, OffsetDateTime start, OffsetDateTime end, UUID student, UUID instructor) {
    if (start == null
        || end == null
        || !end.isAfter(start)
        || Duration.between(start, end).compareTo(Duration.ofDays(31)) > 0)
      throw BookingException.invalid("Période positive de 31 jours maximum.");
    // Ne pas autoriser un filtre moniteur à contourner le contrôle d'un élève.
    planning.permitCalendar(actor, student, student == null ? instructor : null);
    return repository.sessions(start, end).stream()
        .filter(s -> instructor == null || instructor.equals(s.instructorId()))
        .filter(
            s ->
                student == null
                    || repository.registrations(s.id()).stream()
                        .anyMatch(r -> r.studentId().equals(student)))
        .toList();
  }

  @Transactional(readOnly = true)
  public List<Registration> registrations(UUID actor, UUID id, UUID student) {
    var s = require(id, false);
    planning.permitCalendar(actor, student, student == null ? s.instructorId() : null);
    return repository.registrations(id).stream()
        .filter(r -> student == null || student.equals(r.studentId()))
        .toList();
  }
}
