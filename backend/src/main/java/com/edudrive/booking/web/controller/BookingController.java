package com.edudrive.booking.web.controller;

import static com.edudrive.booking.web.dto.BookingDtos.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.web.*;
import com.edudrive.booking.web.dto.*;
import com.edudrive.planning.application.service.PlanningService;
import io.swagger.v3.oas.annotations.*;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "M2 - Réservations")
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT")
@SecurityRequirement(name = "bearerAuth")
public class BookingController {
  private final BookingService bookings;
  private final LessonTypeService types;
  private final ActorResolver actors;
  private final PlanningService planning;

  public BookingController(
      BookingService b, LessonTypeService t, ActorResolver a, PlanningService p) {
    bookings = b;
    types = t;
    actors = a;
    planning = p;
  }

  @GetMapping("/lesson-types")
  @Operation(summary = "Consulter les types de leçons")
  public List<TypeView> types(Principal p) {
    return types.list(actors.require(p)).stream().map(BookingDtoMapper::type).toList();
  }

  @PostMapping("/lesson-types")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Créer un type de leçon")
  public TypeView createType(Principal p, @Valid @RequestBody TypeInput d) {
    return BookingDtoMapper.type(
        types.create(actors.require(p), d.name(), d.licenseCategory(), d.durationMinutes()));
  }

  @PutMapping("/lesson-types/{id}")
  @Operation(summary = "Modifier le catalogue sans réécrire les leçons passées")
  public TypeView updateType(Principal p, @PathVariable UUID id, @Valid @RequestBody TypeInput d) {
    return BookingDtoMapper.type(
        types.update(actors.require(p), id, d.name(), d.licenseCategory(), d.durationMinutes()));
  }

  @PostMapping("/bookings")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Demander une leçon ou réserver atomiquement avec confirm=true")
  public LessonView create(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @Valid @RequestBody BookingInput d) {
    return BookingDtoMapper.lesson(
        bookings.create(
            actors.require(p),
            command,
            d.lessonTypeId(),
            d.studentId(),
            d.startTime(),
            d.instructorId(),
            d.vehicleId(),
            d.confirm(),
            d.allowOverdraft()));
  }

  @GetMapping("/bookings")
  @Operation(summary = "Consulter les réservations dans une période de 31 jours maximum")
  public List<LessonView> list(
      Principal p,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime end,
      @RequestParam(required = false) UUID studentId,
      @RequestParam(required = false) UUID instructorId,
      @RequestParam(required = false) UUID vehicleId) {
    return planning
        .calendar(actors.require(p), start, end, studentId, instructorId, vehicleId)
        .stream()
        .map(BookingDtoMapper::lesson)
        .toList();
  }

  @GetMapping("/lessons/{id}")
  @Operation(summary = "Consulter une leçon autorisée")
  public LessonView get(Principal p, @PathVariable UUID id) {
    return BookingDtoMapper.lesson(bookings.find(actors.require(p), id));
  }

  @PostMapping("/lessons/{id}/schedule")
  @Operation(summary = "Planifier une demande avec moniteur et véhicule")
  public LessonView schedule(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody ScheduleInput d) {
    return BookingDtoMapper.lesson(
        bookings.schedule(
            actors.require(p),
            command,
            id,
            d.expectedVersion(),
            d.startTime(),
            d.instructorId(),
            d.vehicleId()));
  }

  @PostMapping("/lessons/{id}/confirmations")
  @Operation(summary = "Confirmer et retenir les heures du forfait")
  public LessonView confirm(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody FinancialInput d) {
    return BookingDtoMapper.lesson(
        bookings.confirm(actors.require(p), command, id, d.expectedVersion(), d.allowOverdraft()));
  }

  @PostMapping("/lessons/{id}/starts")
  @Operation(summary = "Démarrer la séance depuis le module pédagogique")
  public LessonView start(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody VersionInput d) {
    return BookingDtoMapper.lesson(
        bookings.start(actors.require(p), command, id, d.expectedVersion()));
  }

  @PostMapping("/lessons/{id}/completions")
  @Operation(summary = "Terminer la séance et régler les heures une seule fois")
  public LessonView complete(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody FinancialInput d) {
    return BookingDtoMapper.lesson(
        bookings.complete(actors.require(p), command, id, d.expectedVersion(), d.allowOverdraft()));
  }

  @PostMapping("/lessons/{id}/cancellations")
  @Operation(summary = "Annuler hors arbitrage obligatoire")
  public LessonView cancel(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody CancellationInput d) {
    return BookingDtoMapper.lesson(
        bookings.cancel(actors.require(p), command, id, d.expectedVersion(), d.reason()));
  }

  @PostMapping("/lessons/{id}/reschedules")
  @Operation(summary = "Reporter une leçon sans perdre l'ancienne réservation en cas d'échec")
  public LessonView reschedule(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody ScheduleInput d) {
    return BookingDtoMapper.lesson(
        bookings.reschedule(
            actors.require(p),
            command,
            id,
            d.expectedVersion(),
            d.startTime(),
            d.instructorId(),
            d.vehicleId()));
  }

  @PutMapping("/lessons/{id}/assignments")
  @Operation(summary = "Réaffecter les ressources ; arbitrage obligatoire à moins de 24 heures")
  public LessonView assign(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody ScheduleInput d) {
    return reschedule(p, command, id, d);
  }

  @PostMapping("/lessons/{id}/absences")
  @Operation(summary = "Constater l'absence, avec exemption réservée au secrétaire")
  public LessonView absent(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody AbsenceInput d) {
    return BookingDtoMapper.lesson(
        bookings.absent(actors.require(p), command, id, d.expectedVersion(), d.justified()));
  }

  @PostMapping("/lessons/{id}/change-requests")
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Soumettre une modification à l'arbitrage")
  public ChangeView change(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody ChangeInput d) {
    return BookingDtoMapper.change(
        bookings.requestChange(
            actors.require(p),
            command,
            id,
            d.expectedVersion(),
            d.action(),
            d.proposedStart(),
            d.instructorId(),
            d.vehicleId(),
            d.reason(),
            d.explanation()));
  }

  @GetMapping("/change-requests")
  @Operation(summary = "Lister les arbitrages en attente pour le secrétaire")
  public List<ChangeView> changes(Principal p) {
    return bookings.pendingChanges(actors.require(p)).stream()
        .map(BookingDtoMapper::change)
        .toList();
  }

  @PostMapping("/change-requests/{id}/decisions")
  @Operation(summary = "Accepter ou refuser une modification avec motif")
  public ChangeView decide(
      Principal p,
      @RequestHeader("Idempotency-Key") UUID command,
      @PathVariable UUID id,
      @Valid @RequestBody DecisionInput d) {
    return BookingDtoMapper.change(
        bookings.decideChange(actors.require(p), command, id, d.accepted(), d.reason()));
  }
}
