package com.edudrive.booking.application.service;

import static com.edudrive.booking.domain.model.ChangeRequest.Reason.*;
import static com.edudrive.booking.domain.model.LessonStatus.*;
import static com.edudrive.booking.domain.port.StudentAccess.Permission.*;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import com.edudrive.planning.application.service.PlanningFacts;
import com.edudrive.planning.application.service.PlanningService;
import com.edudrive.planning.domain.port.AdvancedPlanningRepository;
import com.edudrive.planning.domain.port.ReleasedSlots;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.function.UnaryOperator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BookingService implements LessonLifecycle, VehicleUnavailabilityListener {
  private final LessonRepository lessons;
  private final LessonTypeService types;
  private final PlanningService planning;
  private final ChangeRequestRepository changes;
  private final ResourceLocks locks;
  private final BookingJournal journal;
  private final IntegrationGateway integrations;
  private final BookingPolicy policy;
  private final AdvancedPlanningRepository advanced;
  private final PlanningFacts facts;
  private final ReleasedSlots releases;
  private final boolean flashEnabled;

  public BookingService(
      LessonRepository l,
      LessonTypeService t,
      PlanningService p,
      ChangeRequestRepository c,
      ResourceLocks r,
      BookingJournal j,
      IntegrationGateway i,
      BookingPolicy b,
      AdvancedPlanningRepository advanced,
      PlanningFacts facts,
      ReleasedSlots releases,
      @Value("${edudrive.planning.flash-short-notice-enabled:true}") boolean flashEnabled) {
    lessons = l;
    types = t;
    planning = p;
    changes = c;
    locks = r;
    journal = j;
    integrations = i;
    policy = b;
    this.advanced = advanced;
    this.facts = facts;
    this.releases = releases;
    this.flashEnabled = flashEnabled;
  }

  private String fingerprint(Object... values) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(Arrays.deepToString(values).getBytes(StandardCharsets.UTF_8)));
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private Optional<Lesson> replay(UUID actor, UUID command, String fingerprint) {
    Objects.requireNonNull(command, "La clé de commande est obligatoire.");
    locks.lock("command:" + command);
    var receipt = journal.findCommand(command);
    if (receipt.isEmpty()) {
      if (changes.find(command).isPresent())
        throw BookingException.conflict(
            "IDEMPOTENCY_CONFLICT", "Clé déjà utilisée pour une demande de modification.");
      return Optional.empty();
    }
    if (!receipt.get().actor().equals(actor) || !receipt.get().fingerprint().equals(fingerprint))
      throw BookingException.conflict(
          "IDEMPOTENCY_CONFLICT", "Cette clé de commande a déjà un autre contenu.");
    return Optional.of(
        lessons
            .find(receipt.get().lessonId())
            .orElseThrow(() -> BookingException.missing("Leçon")));
  }

  private Lesson record(UUID actor, UUID command, String fp, Lesson lesson, String eventType) {
    var saved = lessons.save(lesson);
    journal.recordCommand(command, actor, fp, saved.getId());
    journal.recordEvent(saved, eventType, policy.now());
    releases.record(actor, saved);
    return saved;
  }

  private Lesson execute(
      UUID actor,
      UUID command,
      UUID id,
      long version,
      StudentAccess.Permission permission,
      String fp,
      String eventType,
      UnaryOperator<Lesson> operation) {
    // Le verrou de commande précède celui de la leçon : un rejeu n'applique jamais deux effets.
    locks.lock("command:" + command);
    var current = lessons.findForUpdate(id).orElseThrow(() -> BookingException.missing("Leçon"));
    integrations.permit(actor, permission, current.getStudentId(), current.getInstructorId());
    var replayed = replay(actor, command, fp);
    if (replayed.isPresent()) return replayed.get();
    if (current.getVersion() != version)
      throw BookingException.conflict(
          "STALE_VERSION", "La leçon a été modifiée : actualiser sa version.");
    return record(actor, command, fp, operation.apply(current), eventType);
  }

  public Lesson create(
      UUID actor,
      UUID command,
      UUID typeId,
      UUID student,
      OffsetDateTime start,
      UUID instructor,
      UUID vehicle,
      boolean confirm,
      boolean overdraft) {
    return createInternal(
        actor, command, typeId, student, start, instructor, vehicle, confirm, overdraft, null);
  }

  private Lesson createInternal(
      UUID actor,
      UUID command,
      UUID typeId,
      UUID student,
      OffsetDateTime start,
      UUID instructor,
      UUID vehicle,
      boolean confirm,
      boolean overdraft,
      UUID flashId) {
    integrations.permit(actor, REQUEST_LESSON, student, instructor);
    if (confirm) integrations.permit(actor, CONFIRM_LESSON, student, instructor);
    var fp =
        flashId == null
            ? fingerprint("CREATE", typeId, student, start, instructor, vehicle, confirm, overdraft)
            : fingerprint("FLASH", flashId, typeId, student, start, instructor, vehicle);
    var existing = replay(actor, command, fp);
    if (existing.isPresent()) return existing.get();
    if (flashId == null) policy.requireNotice(start);
    else if (!start.isAfter(policy.now()))
      throw BookingException.invalid("Le créneau flash a déjà commencé.");
    var type = types.require(typeId);
    integrations.students().requireEligibleStudent(actor, student, type.getLicenseCategory());
    var lesson =
        new Lesson(
            UUID.randomUUID(),
            type,
            start,
            start.plusMinutes(type.getDurationMinutes()),
            REQUESTED,
            student,
            instructor,
            vehicle);
    if (confirm) {
      requireAssignments(instructor, vehicle);
      lockResources(lesson, instructor, vehicle);
      checkAssignment(actor, lesson, start, instructor, vehicle);
      lesson = lessons.save(lesson.schedule(start, instructor, vehicle));
      hold(actor, command, lesson, overdraft);
      lesson = lesson.transition(CONFIRMED, policy.now());
    }
    return record(actor, command, fp, lesson, confirm ? "LessonConfirmed" : "LessonRequested");
  }

  /**
   * Seule cette entrée contrôlée peut déroger au préavis ; aucun paramètre REST de contournement.
   */
  public Lesson claimFlash(
      UUID actor, UUID command, UUID flashId, UUID student, boolean acceptShortNotice) {
    integrations.permit(actor, CONFIRM_LESSON, student, null);
    locks.lock("command:" + command);
    var f =
        advanced.flash(flashId, true).orElseThrow(() -> BookingException.missing("Créneau flash"));
    String fp =
        fingerprint(
            "FLASH",
            flashId,
            f.lessonTypeId(),
            student,
            f.startTime(),
            f.instructorId(),
            f.vehicleId());
    if (!flashEnabled)
      throw BookingException.conflict(
          "FLASH_DISABLED", "L'exception de préavis flash est désactivée.");
    if (!acceptShortNotice)
      throw BookingException.invalid("L'acceptation explicite du délai court est obligatoire.");
    var previous = replay(actor, command, fp);
    if (previous.isPresent()) return previous.get();
    var now = policy.now();
    if (!f.status().equals("OPEN") || !now.isBefore(f.expiresAt()))
      throw BookingException.conflict("FLASH_CLOSED", "Cette offre est expirée ou déjà attribuée.");
    var invitation =
        advanced.invitations(flashId).stream()
            .filter(
                i ->
                    i.studentId().equals(student)
                        && !now.isBefore(i.opensAt())
                        && now.isBefore(i.expiresAt()))
            .findFirst()
            .orElseThrow(
                () ->
                    BookingException.conflict(
                        "NOT_YOUR_TURN", "Aucune invitation active pour cet élève."));
    locks.lock("wait-entry:" + invitation.waitId());
    var entry = advanced.waitEntry(invitation.waitId()).orElseThrow();
    if (!entry.status().equals("ACTIVE"))
      throw BookingException.conflict(
          "WAITLIST_INACTIVE", "L'inscription en attente n'est plus active.");
    // Disponibilités, flotte, permis, forfait et exclusions SQL sont revérifiés dans la
    // transaction.
    var lesson =
        createInternal(
            actor,
            command,
            f.lessonTypeId(),
            student,
            f.startTime(),
            f.instructorId(),
            f.vehicleId(),
            true,
            false,
            flashId);
    advanced.flashStatus(flashId, "CLAIMED", lesson.getId());
    advanced.waitStatus(entry.id(), "FULFILLED");
    facts.record(flashId, "FlashClaimed", f.version() + 1, student, f.instructorId());
    return lesson;
  }

  public Lesson schedule(
      UUID actor,
      UUID command,
      UUID id,
      long version,
      OffsetDateTime start,
      UUID instructor,
      UUID vehicle) {
    return execute(
        actor,
        command,
        id,
        version,
        SCHEDULE_LESSON,
        fingerprint("SCHEDULE", id, version, start, instructor, vehicle),
        "LessonScheduled",
        l -> {
          policy.requireNotice(start);
          requireAssignments(instructor, vehicle);
          lockResources(l, instructor, vehicle);
          checkAssignment(actor, l, start, instructor, vehicle);
          return l.schedule(start, instructor, vehicle);
        });
  }

  public Lesson confirm(UUID actor, UUID command, UUID id, long version, boolean overdraft) {
    return execute(
        actor,
        command,
        id,
        version,
        CONFIRM_LESSON,
        fingerprint("CONFIRM", id, version, overdraft),
        "LessonConfirmed",
        l -> {
          var next = l.transition(CONFIRMED, policy.now());
          policy.requireNotice(l.getStartTime());
          lockResources(l, l.getInstructorId(), l.getVehicleId());
          checkAssignment(actor, l, l.getStartTime(), l.getInstructorId(), l.getVehicleId());
          hold(actor, command, l, overdraft);
          return next;
        });
  }

  private void hold(UUID actor, UUID command, Lesson l, boolean overdraft) {
    if (overdraft)
      integrations.permit(actor, OVERRIDE_BALANCE, l.getStudentId(), l.getInstructorId());
    var ledger = integrations.ledger();
    if (!overdraft
        && ledger.availableMinutes(l.getStudentId()) < l.getLessonType().getDurationMinutes())
      throw new BookingException(
          BookingException.Kind.INSUFFICIENT_BALANCE,
          "INSUFFICIENT_MINUTES",
          "Solde du forfait insuffisant.");
    ledger.hold(
        l.getId(), l.getStudentId(), l.getLessonType().getDurationMinutes(), command, overdraft);
  }

  private void requireAssignments(UUID instructor, UUID vehicle) {
    if (instructor == null || vehicle == null)
      throw BookingException.invalid("Le moniteur et le véhicule sont obligatoires.");
  }

  private void lockResources(Lesson l, UUID instructor, UUID vehicle) {
    // Inclure anciennes et nouvelles ressources dans un ordre stable évite les verrous croisés.
    java.util.stream.Stream.of(
            "student:" + l.getStudentId(),
            l.getInstructorId() == null ? null : "instructor:" + l.getInstructorId(),
            l.getVehicleId() == null ? null : "vehicle:" + l.getVehicleId(),
            instructor == null ? null : "instructor:" + instructor,
            vehicle == null ? null : "vehicle:" + vehicle)
        .filter(Objects::nonNull)
        .distinct()
        .sorted()
        .forEach(locks::lock);
  }

  private void checkAssignment(
      UUID actor, Lesson l, OffsetDateTime start, UUID instructor, UUID vehicle) {
    requireAssignments(instructor, vehicle);
    integrations
        .students()
        .requireEligibleStudent(actor, l.getStudentId(), l.getLessonType().getLicenseCategory());
    integrations
        .students()
        .requireQualifiedInstructor(actor, instructor, l.getLessonType().getLicenseCategory());
    var end = start.plusMinutes(l.getLessonType().getDurationMinutes());
    integrations
        .fleet()
        .requireEligible(vehicle, l.getLessonType().getLicenseCategory(), start, end);
    planning.requireAvailable(instructor, start, end, l.getId());
    for (var other : lessons.search(start, end, null, null, null))
      if (other.occupiesResources()
          && !other.getId().equals(l.getId())
          && (other.getStudentId().equals(l.getStudentId())
              || vehicle.equals(other.getVehicleId())))
        throw BookingException.conflict(
            "RESOURCE_BUSY", "L'élève ou le véhicule a déjà une leçon.");
    // Les contraintes d'exclusion PostgreSQL restent la protection finale, y compris hors de ce
    // service.
  }

  @Transactional(readOnly = true)
  public Lesson find(UUID actor, UUID id) {
    var l = lessons.find(id).orElseThrow(() -> BookingException.missing("Leçon"));
    integrations.permit(actor, VIEW_LESSON, l.getStudentId(), l.getInstructorId());
    return l;
  }

  public Lesson start(UUID actor, UUID command, UUID id, long version) {
    return execute(
        actor,
        command,
        id,
        version,
        RUN_LESSON,
        fingerprint("START", id, version),
        "LessonStarted",
        l -> {
          lockResources(l, l.getInstructorId(), l.getVehicleId());
          var now = policy.now();
          if (now.isBefore(l.getStartTime()) || !now.isBefore(l.getEndTime()))
            throw BookingException.invalid(
                "Démarrage autorisé uniquement pendant l'horaire planifié.");
          if (lessons.hasRunningLesson(
              l.getStudentId(), l.getInstructorId(), l.getVehicleId(), l.getId()))
            throw BookingException.conflict(
                "RESOURCE_IN_USE", "Une autre séance utilise encore une de ces ressources.");
          integrations
              .fleet()
              .requireEligible(
                  l.getVehicleId(),
                  l.getLessonType().getLicenseCategory(),
                  l.getStartTime(),
                  l.getEndTime());
          return l.transition(IN_PROGRESS, now);
        });
  }

  public Lesson complete(UUID actor, UUID command, UUID id, long version, boolean overdraft) {
    return execute(
        actor,
        command,
        id,
        version,
        RUN_LESSON,
        fingerprint("COMPLETE", id, version, overdraft),
        "LessonCompleted",
        l -> {
          lockResources(l, l.getInstructorId(), l.getVehicleId());
          var next = l.transition(COMPLETED, policy.now());
          if (overdraft)
            integrations.permit(actor, OVERRIDE_BALANCE, l.getStudentId(), l.getInstructorId());
          integrations
              .ledger()
              .settle(
                  l.getId(), l.getStudentId(), policy.completedMinutes(next), command, overdraft);
          return next;
        });
  }

  public Lesson cancel(
      UUID actor, UUID command, UUID id, long version, ChangeRequest.Reason reason) {
    return execute(
        actor,
        command,
        id,
        version,
        CANCEL_LESSON,
        fingerprint("CANCEL", id, version, reason),
        "LessonCancelled",
        l -> applyCancel(actor, command, l, reason, false));
  }

  private Lesson applyCancel(
      UUID actor, UUID command, Lesson l, ChangeRequest.Reason reason, boolean approved) {
    Objects.requireNonNull(reason);
    var next = l.transition(CANCELLED, policy.now());
    if (!approved && policy.isLate(l))
      throw BookingException.conflict(
          "ARBITRATION_REQUIRED", "À moins de 24 heures, soumettre une demande de modification.");
    if (reason != PERSONAL)
      integrations.permit(actor, ARBITRATE, l.getStudentId(), l.getInstructorId());
    lockResources(l, l.getInstructorId(), l.getVehicleId());
    if (l.getStatus() == CONFIRMED) {
      if (policy.isLate(l) && reason == PERSONAL)
        integrations
            .ledger()
            .settle(
                l.getId(),
                l.getStudentId(),
                l.getLessonType().getDurationMinutes(),
                command,
                false);
      else integrations.ledger().release(l.getId(), l.getStudentId(), command);
    }
    return next;
  }

  public Lesson reschedule(
      UUID actor,
      UUID command,
      UUID id,
      long version,
      OffsetDateTime start,
      UUID instructor,
      UUID vehicle) {
    return execute(
        actor,
        command,
        id,
        version,
        RESCHEDULE_LESSON,
        fingerprint("RESCHEDULE", id, version, start, instructor, vehicle),
        "LessonRescheduled",
        l -> applyReschedule(actor, l, start, instructor, vehicle, false));
  }

  private Lesson applyReschedule(
      UUID actor, Lesson l, OffsetDateTime start, UUID instructor, UUID vehicle, boolean approved) {
    if (!approved && policy.isLate(l))
      throw BookingException.conflict(
          "ARBITRATION_REQUIRED", "À moins de 24 heures, un arbitrage est obligatoire.");
    if (approved) {
      if (start == null || !start.isAfter(policy.now()))
        throw BookingException.invalid("Le nouveau début doit être futur.");
    } else policy.requireNotice(start);
    var next = l.reschedule(start, instructor, vehicle);
    requireAssignments(instructor, vehicle);
    lockResources(l, instructor, vehicle);
    checkAssignment(actor, l, start, instructor, vehicle);
    return next;
  }

  public Lesson absent(UUID actor, UUID command, UUID id, long version, boolean justified) {
    return execute(
        actor,
        command,
        id,
        version,
        DECLARE_ABSENCE,
        fingerprint("ABSENT", id, version, justified),
        "LessonAbsent",
        l -> {
          if (policy.now().isBefore(l.getStartTime()))
            throw BookingException.invalid(
                "Impossible de constater l'absence avant le début prévu.");
          var next = l.transition(ABSENT, policy.now());
          lockResources(l, l.getInstructorId(), l.getVehicleId());
          if (justified) {
            integrations.permit(actor, ARBITRATE, l.getStudentId(), l.getInstructorId());
            integrations.ledger().release(l.getId(), l.getStudentId(), command);
          } else
            integrations
                .ledger()
                .settle(
                    l.getId(),
                    l.getStudentId(),
                    l.getLessonType().getDurationMinutes(),
                    command,
                    false);
          return next;
        });
  }

  public ChangeRequest requestChange(
      UUID actor,
      UUID command,
      UUID lessonId,
      long version,
      ChangeRequest.Action action,
      OffsetDateTime start,
      UUID instructor,
      UUID vehicle,
      ChangeRequest.Reason reason,
      String explanation) {
    locks.lock("command:" + command);
    var l = lessons.findForUpdate(lessonId).orElseThrow(() -> BookingException.missing("Leçon"));
    integrations.permit(
        actor,
        action == ChangeRequest.Action.CANCEL ? CANCEL_LESSON : RESCHEDULE_LESSON,
        l.getStudentId(),
        l.getInstructorId());
    if (action == null
        || reason == null
        || explanation == null
        || explanation.isBlank()
        || explanation.length() > 500)
      throw BookingException.invalid("Action, motif et explication sont obligatoires.");
    if (action != ChangeRequest.Action.CANCEL
        && (start == null || !start.isAfter(policy.now()) || instructor == null || vehicle == null))
      throw BookingException.invalid("Proposition de report ou réaffectation incomplète.");
    var proposal =
        new ChangeRequest(
            command,
            lessonId,
            actor,
            action,
            start,
            instructor,
            vehicle,
            reason,
            explanation,
            version,
            ChangeRequest.Status.PENDING,
            null,
            null,
            null);
    var old = changes.find(command);
    if (old.isPresent()) {
      var o = old.get();
      if (!o.lessonId().equals(lessonId)
          || !o.requestedBy().equals(actor)
          || o.action() != action
          || !Objects.equals(o.proposedStart(), start)
          || !Objects.equals(o.instructorId(), instructor)
          || !Objects.equals(o.vehicleId(), vehicle)
          || o.reason() != reason
          || !Objects.equals(o.explanation(), explanation)
          || o.lessonVersion() != version)
        throw BookingException.conflict(
            "IDEMPOTENCY_CONFLICT", "Cette clé vise une autre proposition.");
      return o;
    }
    if (journal.findCommand(command).isPresent())
      throw BookingException.conflict("IDEMPOTENCY_CONFLICT", "Cette clé est déjà utilisée.");
    if (l.getVersion() != version)
      throw BookingException.conflict("STALE_VERSION", "Version de leçon périmée.");
    if (l.getStatus() != REQUESTED && l.getStatus() != SCHEDULED && l.getStatus() != CONFIRMED)
      throw BookingException.conflict("INVALID_TRANSITION", "La leçon ne peut plus être modifiée.");
    return changes.save(proposal);
  }

  public ChangeRequest decideChange(
      UUID actor, UUID command, UUID requestId, boolean accepted, String reason) {
    if (reason == null || reason.isBlank() || reason.length() > 500)
      throw BookingException.invalid("Une décision motivée est obligatoire.");
    locks.lock("command:" + command);
    var request =
        changes
            .findForUpdate(requestId)
            .orElseThrow(() -> BookingException.missing("Demande de modification"));
    var l = lessons.findForUpdate(request.lessonId()).orElseThrow();
    integrations.permit(actor, ARBITRATE, l.getStudentId(), l.getInstructorId());
    if (request.status() != ChangeRequest.Status.PENDING) {
      if (command.equals(request.decisionCommandId())
          && Objects.equals(accepted, request.accepted())
          && reason.equals(request.decisionReason())) {
        if (journal.findCommand(command).filter(r -> r.actor().equals(actor)).isEmpty())
          throw BookingException.conflict(
              "IDEMPOTENCY_CONFLICT", "Cette décision appartient à un autre auteur.");
        return request;
      }
      throw BookingException.conflict("ALREADY_DECIDED", "Cette demande a déjà une décision.");
    }
    var fp = fingerprint("DECIDE", requestId, accepted, reason);
    if (journal.findCommand(command).isPresent() || changes.find(command).isPresent())
      throw BookingException.conflict("IDEMPOTENCY_CONFLICT", "Clé déjà utilisée.");
    if (l.getVersion() != request.lessonVersion())
      throw BookingException.conflict("STALE_VERSION", "La leçon a changé depuis la demande.");
    if (accepted) {
      var next =
          request.action() == ChangeRequest.Action.CANCEL
              ? applyCancel(actor, command, l, request.reason(), true)
              : applyReschedule(
                  actor,
                  l,
                  request.proposedStart(),
                  request.instructorId(),
                  request.vehicleId(),
                  true);
      record(actor, command, fp, next, "LessonChanged");
    } else journal.recordCommand(command, actor, fp, l.getId());
    return changes.save(
        new ChangeRequest(
            request.id(),
            request.lessonId(),
            request.requestedBy(),
            request.action(),
            request.proposedStart(),
            request.instructorId(),
            request.vehicleId(),
            request.reason(),
            request.explanation(),
            request.lessonVersion(),
            accepted ? ChangeRequest.Status.APPROVED : ChangeRequest.Status.REJECTED,
            command,
            accepted,
            reason));
  }

  @Transactional(readOnly = true)
  public List<ChangeRequest> pendingChanges(UUID actor) {
    integrations.permit(actor, ARBITRATE, null, null);
    return changes.findPending();
  }

  public List<Lesson> vehicleUnavailable(
      UUID eventId, UUID vehicle, OffsetDateTime start, OffsetDateTime end) {
    if (eventId == null
        || vehicle == null
        || start == null
        || end == null
        || !end.isAfter(start)
        || Duration.between(start, end).compareTo(Duration.ofDays(31)) > 0)
      throw BookingException.invalid(
          "Signalement véhicule incomplet ou période supérieure à 31 jours.");
    locks.lock("fleet-event:" + eventId);
    locks.resources(null, null, vehicle);
    var impacted =
        lessons.search(start, end, null, null, vehicle).stream()
            .filter(Lesson::occupiesResources)
            .toList();
    // La décision de réaffectation appartient au secrétaire ; M4 reçoit les leçons concernées.
    impacted.forEach(l -> journal.recordVehicleUnavailability(eventId, l, policy.now()));
    return impacted;
  }
}
