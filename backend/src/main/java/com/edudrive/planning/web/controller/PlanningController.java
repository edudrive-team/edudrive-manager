package com.edudrive.planning.web.controller;

import static com.edudrive.planning.web.dto.PlanningDtos.*;

import com.edudrive.booking.application.service.BookingPolicy;
import com.edudrive.booking.web.ActorResolver;
import com.edudrive.booking.web.dto.*;
import com.edudrive.booking.web.dto.BookingDtos.LessonView;
import com.edudrive.planning.application.service.PlanningService;
import com.edudrive.planning.domain.model.InstructorPeriod;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "M2 - Planification")
@SecurityRequirement(name = "bearerAuth")
public class PlanningController {
  private final PlanningService planning;
  private final ActorResolver actors;
  private final BookingPolicy policy;

  public PlanningController(PlanningService p, ActorResolver a, BookingPolicy b) {
    planning = p;
    actors = a;
    policy = b;
  }

  private PeriodView create(Principal p, PeriodInput d, InstructorPeriod.Kind kind) {
    return PeriodView.from(
        planning.create(
            actors.require(p), d.instructorId(), d.startTime(), d.endTime(), kind, d.reason()));
  }

  @PostMapping("/availabilities")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Déclarer une plage de disponibilité")
  public PeriodView available(Principal p, @Valid @RequestBody PeriodInput d) {
    return create(p, d, InstructorPeriod.Kind.AVAILABLE);
  }

  @PostMapping("/unavailabilities")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Déclarer une indisponibilité sans invalider une réservation existante")
  public PeriodView unavailable(Principal p, @Valid @RequestBody PeriodInput d) {
    return create(p, d, InstructorPeriod.Kind.UNAVAILABLE);
  }

  @PostMapping("/leave-requests")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Demander un congé")
  public PeriodView leave(Principal p, @Valid @RequestBody PeriodInput d) {
    return create(p, d, InstructorPeriod.Kind.LEAVE);
  }

  @GetMapping("/instructor-periods")
  @Operation(summary = "Consulter les plages et demandes de congé autorisées")
  public List<PeriodView> list(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime end,
      @RequestParam(required = false) UUID instructorId) {
    return planning.list(actors.require(p), start, end, instructorId).stream()
        .map(PeriodView::from)
        .toList();
  }

  @PutMapping("/instructor-periods/{id}")
  @Operation(summary = "Modifier une disponibilité ou une indisponibilité")
  public PeriodView update(Principal p, @PathVariable UUID id, @Valid @RequestBody PeriodUpdate d) {
    return PeriodView.from(
        planning.update(actors.require(p), id, d.startTime(), d.endTime(), d.reason()));
  }

  @DeleteMapping("/instructor-periods/{id}")
  @Operation(summary = "Annuler une plage en conservant son historique")
  public PeriodView cancel(Principal p, @PathVariable UUID id) {
    return PeriodView.from(planning.cancel(actors.require(p), id));
  }

  @PostMapping("/leave-requests/{id}/decisions")
  @Operation(summary = "Approuver ou refuser un congé")
  public PeriodView decide(
      Principal p, @PathVariable UUID id, @Valid @RequestBody LeaveDecision d) {
    return PeriodView.from(planning.decideLeave(actors.require(p), id, d.accepted()));
  }

  @GetMapping("/slots")
  @Operation(
      summary = "Calculer les créneaux disponibles ; confirmer revérifie toujours les ressources")
  public List<PlanningService.Slot> slots(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestParam UUID lessonTypeId,
      @RequestParam(required = false) UUID instructorId,
      @RequestParam(required = false) Integer durationMinutes,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) UUID vehicleId) {
    return planning.slots(
        actors.require(p), date, instructorId, lessonTypeId, durationMinutes, studentId, vehicleId);
  }

  private List<LessonView> calendar(
      Principal p, LocalDate date, int days, UUID student, UUID instructor, UUID vehicle) {
    var start = date.atStartOfDay(policy.zone()).toOffsetDateTime();
    var end = date.plusDays(days).atStartOfDay(policy.zone()).toOffsetDateTime();
    return planning.calendar(actors.require(p), start, end, student, instructor, vehicle).stream()
        .map(BookingDtoMapper::lesson)
        .toList();
  }

  @GetMapping("/calendars/daily")
  @Operation(summary = "Consulter un calendrier journalier")
  public List<LessonView> daily(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) UUID instructorId,
      @RequestParam(required = false) UUID vehicleId) {
    return calendar(p, date, 1, studentId, instructorId, vehicleId);
  }

  @GetMapping("/calendars/weekly")
  @Operation(summary = "Consulter la semaine du lundi au dimanche")
  public List<LessonView> weekly(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) UUID instructorId,
      @RequestParam(required = false) UUID vehicleId) {
    return calendar(
        p,
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
        7,
        studentId,
        instructorId,
        vehicleId);
  }

  @GetMapping("/calendars/global")
  @Operation(summary = "Calendrier global réservé au secrétaire ou à l'administrateur")
  public List<LessonView> global(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime end,
      @RequestParam(required = false) UUID instructorId,
      @RequestParam(required = false) UUID vehicleId) {
    var actor = actors.require(p);
    // Même avec un filtre moniteur, cette route conserve l'autorisation du calendrier global.
    planning.permitCalendar(actor, null, null);
    return planning.calendar(actor, start, end, null, instructorId, vehicleId).stream()
        .map(BookingDtoMapper::lesson)
        .toList();
  }
}
