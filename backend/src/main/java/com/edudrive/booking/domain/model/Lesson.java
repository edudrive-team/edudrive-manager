package com.edudrive.booking.domain.model;

import java.time.*;
import java.util.*;

/** La copie du type préserve l'historique malgré une modification ultérieure du catalogue. */
public final class Lesson {
  private final UUID id;
  private final LessonType lessonType;
  private final OffsetDateTime startTime;
  private final OffsetDateTime endTime;
  private final LessonStatus status;
  private final UUID studentId;
  private final UUID instructorId;
  private final UUID vehicleId;
  private final OffsetDateTime actualStartTime;
  private final OffsetDateTime actualEndTime;
  private final long version;

  public Lesson(
      UUID id,
      LessonType lessonType,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      LessonStatus status,
      UUID studentId,
      UUID instructorId,
      UUID vehicleId) {
    this(
        id,
        lessonType,
        startTime,
        endTime,
        status,
        studentId,
        instructorId,
        vehicleId,
        null,
        null,
        -1);
  }

  public Lesson(
      UUID id,
      LessonType lessonType,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      LessonStatus status,
      UUID studentId,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime actualStartTime,
      OffsetDateTime actualEndTime,
      long version) {
    this.id = Objects.requireNonNull(id, "id obligatoire.");
    this.lessonType = Objects.requireNonNull(lessonType, "lessonType obligatoire.");
    this.startTime = Objects.requireNonNull(startTime, "startTime obligatoire.");
    this.endTime = Objects.requireNonNull(endTime, "endTime obligatoire.");
    this.status = Objects.requireNonNull(status, "status obligatoire.");
    this.studentId = Objects.requireNonNull(studentId, "studentId obligatoire.");
    this.instructorId = instructorId;
    this.vehicleId = vehicleId;
    this.actualStartTime = actualStartTime;
    this.actualEndTime = actualEndTime;
    this.version = version;
    if (!endTime.isAfter(startTime)
        || !Duration.between(startTime, endTime)
            .equals(Duration.ofMinutes(lessonType.getDurationMinutes())))
      throw BookingException.invalid("Les horaires doivent respecter exactement la durée du type.");
    if (status != LessonStatus.REQUESTED
        && status != LessonStatus.CANCELLED
        && (instructorId == null || vehicleId == null))
      throw BookingException.invalid(
          "Le moniteur et le véhicule sont obligatoires après planification.");
    if ((status == LessonStatus.IN_PROGRESS || status == LessonStatus.COMPLETED)
        && actualStartTime == null)
      throw BookingException.invalid("Le début réel est obligatoire.");
    if (status == LessonStatus.COMPLETED && actualEndTime == null)
      throw BookingException.invalid("La fin réelle est obligatoire.");
    if (actualEndTime != null
        && (actualStartTime == null || !actualEndTime.isAfter(actualStartTime)))
      throw BookingException.invalid("Horaires réels incohérents.");
  }

  private void requireTransition(LessonStatus n) {
    if (!LessonStates.of(status).allows(n))
      throw BookingException.conflict(
          "INVALID_TRANSITION", "Transition interdite : " + status + " vers " + n);
  }

  private Lesson copy(
      OffsetDateTime start,
      UUID instructor,
      UUID vehicle,
      LessonStatus next,
      OffsetDateTime actualStart,
      OffsetDateTime actualEnd) {
    return new Lesson(
        id,
        lessonType,
        start,
        start.plusMinutes(lessonType.getDurationMinutes()),
        next,
        studentId,
        instructor,
        vehicle,
        actualStart,
        actualEnd,
        version);
  }

  public Lesson schedule(OffsetDateTime start, UUID instructor, UUID vehicle) {
    requireTransition(LessonStatus.SCHEDULED);
    return copy(start, instructor, vehicle, LessonStatus.SCHEDULED, null, null);
  }

  public Lesson reschedule(OffsetDateTime start, UUID instructor, UUID vehicle) {
    if (status != LessonStatus.SCHEDULED && status != LessonStatus.CONFIRMED)
      throw BookingException.conflict(
          "INVALID_TRANSITION", "La leçon doit être planifiée ou confirmée.");
    return copy(start, instructor, vehicle, status, null, null);
  }

  public Lesson transition(LessonStatus next, OffsetDateTime now) {
    requireTransition(next);
    return copy(
        startTime,
        instructorId,
        vehicleId,
        next,
        next == LessonStatus.IN_PROGRESS ? now : actualStartTime,
        next == LessonStatus.COMPLETED ? now : actualEndTime);
  }

  public boolean occupiesResources() {
    return status == LessonStatus.SCHEDULED
        || status == LessonStatus.CONFIRMED
        || status == LessonStatus.IN_PROGRESS;
  }

  public UUID getId() {
    return id;
  }

  public LessonType getLessonType() {
    return lessonType;
  }

  public OffsetDateTime getStartTime() {
    return startTime;
  }

  public OffsetDateTime getEndTime() {
    return endTime;
  }

  public LessonStatus getStatus() {
    return status;
  }

  public UUID getStudentId() {
    return studentId;
  }

  public UUID getInstructorId() {
    return instructorId;
  }

  public UUID getVehicleId() {
    return vehicleId;
  }

  public OffsetDateTime getActualStartTime() {
    return actualStartTime;
  }

  public OffsetDateTime getActualEndTime() {
    return actualEndTime;
  }

  public long getVersion() {
    return version;
  }
}
