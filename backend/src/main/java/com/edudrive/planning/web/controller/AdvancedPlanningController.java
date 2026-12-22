package com.edudrive.planning.web.controller;

import com.edudrive.booking.application.service.BookingService;
import com.edudrive.booking.web.ActorResolver;
import com.edudrive.booking.web.dto.BookingDtoMapper;
import com.edudrive.booking.web.dto.BookingDtos.LessonView;
import com.edudrive.planning.application.service.*;
import com.edudrive.planning.application.service.PracticalSessionService.SessionInput;
import com.edudrive.planning.application.service.WaitlistService.*;
import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/planning")
@Tag(name = "M2 - Planification avancée")
@SecurityRequirement(name = "bearerAuth")
public class AdvancedPlanningController {
  public record Claim(@NotNull UUID studentId, boolean acceptShortNotice) {}

  public record Version(@PositiveOrZero long version) {}

  public record Candidate(@NotNull UUID studentId) {}

  public record SessionUpdate(@PositiveOrZero long version, @NotNull SessionInput session) {}

  private final ActorResolver actors;
  private final RecommendationService recommendations;
  private final WaitlistService waitlist;
  private final BookingService bookings;
  private final PracticalSessionService exams;
  private final PlanningService planning;
  private final IcsExporter ics;

  public AdvancedPlanningController(
      ActorResolver a,
      RecommendationService r,
      WaitlistService w,
      BookingService b,
      PracticalSessionService e,
      PlanningService p,
      IcsExporter x) {
    actors = a;
    recommendations = r;
    waitlist = w;
    bookings = b;
    exams = e;
    planning = p;
    ics = x;
  }

  @PostMapping("/recommendations")
  @Operation(summary = "Classer des créneaux réellement disponibles avec un score explicable")
  public List<RecommendationService.Recommendation> recommendations(
      Principal p, @RequestBody RecommendationService.Query query) {
    return recommendations.recommend(actors.require(p), query);
  }

  @PostMapping("/lessons/{id}/reassignment-proposals")
  @Operation(
      summary =
          "Proposer des réaffectations sans les appliquer ; validation par l'arbitrage existant")
  public List<RecommendationService.Recommendation> reassignments(
      Principal p, @PathVariable UUID id, @RequestBody RecommendationService.Query query) {
    return recommendations.reassign(actors.require(p), id, query);
  }

  @PostMapping("/waitlist")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "S'inscrire en attente sans bloquer de ressource ni de forfait")
  public WaitEntry join(
      Principal p, @RequestHeader("Idempotency-Key") UUID command, @RequestBody WaitInput body) {
    return waitlist.join(actors.require(p), command, body);
  }

  @GetMapping("/waitlist")
  @Operation(summary = "Consulter sa liste d'attente ou la liste globale autorisée")
  public List<WaitEntry> waiting(Principal p, @RequestParam(required = false) UUID studentId) {
    return waitlist.list(actors.require(p), studentId);
  }

  @PostMapping("/waitlist/{id}/cancellations")
  @Operation(summary = "Quitter une liste d'attente")
  public WaitEntry cancelWaiting(
      Principal p, @PathVariable UUID id, @RequestHeader("Idempotency-Key") UUID command) {
    return waitlist.cancel(actors.require(p), command, id);
  }

  @PostMapping("/flash-slots")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Publier un créneau court aux candidats classés par urgence puis ancienneté")
  public Flash publish(
      Principal p, @RequestHeader("Idempotency-Key") UUID command, @RequestBody FlashInput body) {
    return waitlist.publish(actors.require(p), command, body);
  }

  @GetMapping("/flash-slots")
  @Operation(summary = "Consulter les invitations flash actuellement ouvertes pour un élève")
  public List<Flash> offers(Principal p, @RequestParam UUID studentId) {
    return waitlist.offers(actors.require(p), studentId);
  }

  @PostMapping("/flash-slots/{id}/claims")
  @Operation(summary = "Accepter son invitation active et confirmer atomiquement la leçon")
  public LessonView claim(
      Principal p,
      @PathVariable UUID id,
      @RequestHeader("Idempotency-Key") UUID command,
      @Valid @RequestBody Claim body) {
    return BookingDtoMapper.lesson(
        bookings.claimFlash(
            actors.require(p), command, id, body.studentId(), body.acceptShortNotice()));
  }

  @PostMapping("/flash-slots/{id}/cancellations")
  @Operation(summary = "Annuler une offre non attribuée")
  public Flash cancelFlash(
      Principal p, @PathVariable UUID id, @RequestHeader("Idempotency-Key") UUID command) {
    return waitlist.cancelFlash(actors.require(p), command, id);
  }

  @PostMapping("/practical-sessions")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(
      summary =
          "Planifier les ressources d'une session pratique ; préparation et résultats restent chez"
              + " M3")
  public Session createExam(
      Principal p, @RequestHeader("Idempotency-Key") UUID command, @RequestBody SessionInput body) {
    return exams.create(actors.require(p), command, body);
  }

  @PutMapping("/practical-sessions/{id}")
  @Operation(summary = "Reporter ou réaffecter une session sans conflit avec les leçons")
  public Session updateExam(
      Principal p,
      @PathVariable UUID id,
      @RequestHeader("Idempotency-Key") UUID command,
      @Valid @RequestBody SessionUpdate body) {
    return exams.update(actors.require(p), command, id, body.version(), body.session());
  }

  @PostMapping("/practical-sessions/{id}/cancellations")
  @Operation(summary = "Annuler une session et libérer ses ressources")
  public Session cancelExam(
      Principal p,
      @PathVariable UUID id,
      @RequestHeader("Idempotency-Key") UUID command,
      @Valid @RequestBody Version body) {
    return exams.cancel(actors.require(p), command, id, body.version());
  }

  @GetMapping("/practical-sessions")
  @Operation(summary = "Consulter les sessions autorisées dans une période de 31 jours maximum")
  public List<Session> exams(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime end,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) UUID instructorId) {
    return exams.sessions(actors.require(p), start, end, studentId, instructorId);
  }

  @PostMapping("/practical-sessions/{id}/registrations")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Inscrire un candidat éligible et prêt selon M3 dans la limite des places")
  public Registration register(
      Principal p,
      @PathVariable UUID id,
      @RequestHeader("Idempotency-Key") UUID command,
      @Valid @RequestBody Candidate body) {
    return exams.register(actors.require(p), command, id, body.studentId());
  }

  @GetMapping("/practical-sessions/{id}/registrations")
  @Operation(summary = "Consulter les inscriptions de la session selon son périmètre")
  public List<Registration> registrations(
      Principal p, @PathVariable UUID id, @RequestParam(required = false) UUID studentId) {
    return exams.registrations(actors.require(p), id, studentId);
  }

  @PostMapping("/practical-registrations/{id}/cancellations")
  @Operation(summary = "Annuler une inscription pratique")
  public Registration cancelRegistration(
      Principal p, @PathVariable UUID id, @RequestHeader("Idempotency-Key") UUID command) {
    return exams.cancelRegistration(actors.require(p), command, id);
  }

  @GetMapping(value = "/calendar.ics", produces = "text/calendar")
  @Operation(summary = "Exporter les leçons et examens autorisés au format iCalendar")
  public ResponseEntity<byte[]> calendar(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime end,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) UUID instructorId) {
    UUID actor = actors.require(p);
    var lessons = planning.calendar(actor, start, end, studentId, instructorId, null);
    var sessions = exams.sessions(actor, start, end, studentId, instructorId);
    byte[] bytes;
    if (studentId == null) bytes = ics.export(lessons, sessions);
    else {
      var entries =
          sessions.stream()
              .flatMap(
                  s ->
                      exams.registrations(actor, s.id(), studentId).stream()
                          .map(
                              r ->
                                  new IcsExporter.ExamEntry(
                                      s, r.id(), r.status().equals("CANCELLED"))))
              .toList();
      bytes = ics.exportEntries(lessons, entries);
    }
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"edudrive-planning.ics\"")
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .contentType(MediaType.parseMediaType("text/calendar;charset=UTF-8"))
        .body(bytes);
  }
}
