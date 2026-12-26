package com.edudrive.planning.domain.model;

import java.time.*;
import java.util.UUID;

/** Objets métier détachés de SQL et des contrôleurs. */
public final class AdvancedPlanning {
  private AdvancedPlanning() {}

  public record WaitEntry(
      UUID id,
      UUID studentId,
      UUID lessonTypeId,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime fromTime,
      OffsetDateTime toTime,
      OffsetDateTime createdAt,
      String status) {}

  public record Flash(
      UUID id,
      UUID lessonTypeId,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      OffsetDateTime expiresAt,
      OffsetDateTime createdAt,
      String status,
      UUID lessonId,
      long version) {}

  public record Invitation(
      UUID flashId,
      UUID waitId,
      UUID studentId,
      int rank,
      OffsetDateTime opensAt,
      OffsetDateTime expiresAt) {}

  public record Session(
      UUID id,
      String licenseCategory,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      int capacity,
      String location,
      String status,
      long version) {}

  public record Registration(
      UUID id, UUID sessionId, UUID studentId, String status, OffsetDateTime createdAt) {}

  public record Event(
      UUID id,
      UUID entityId,
      String type,
      long version,
      UUID studentId,
      UUID instructorId,
      OffsetDateTime occurredAt) {}

  public record Reservation(UUID ownerId, OffsetDateTime startTime, OffsetDateTime endTime) {}

  public record Receipt(UUID actorId, String operation, String fingerprint, UUID resultId) {}
}
