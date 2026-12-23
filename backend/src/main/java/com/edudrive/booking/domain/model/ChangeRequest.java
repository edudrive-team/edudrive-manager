package com.edudrive.booking.domain.model;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Proposition soumise à arbitrage, liée à une version précise de la leçon. */
public record ChangeRequest(
    UUID id,
    UUID lessonId,
    UUID requestedBy,
    Action action,
    OffsetDateTime proposedStart,
    UUID instructorId,
    UUID vehicleId,
    Reason reason,
    String explanation,
    long lessonVersion,
    Status status,
    UUID decisionCommandId,
    Boolean accepted,
    String decisionReason) {
  public enum Action {
    CANCEL,
    RESCHEDULE,
    REASSIGN
  }

  public enum Reason {
    PERSONAL,
    WEATHER,
    SCHOOL_BREAKDOWN,
    JUSTIFIED_ABSENCE
  }

  public enum Status {
    PENDING,
    APPROVED,
    REJECTED
  }
}
