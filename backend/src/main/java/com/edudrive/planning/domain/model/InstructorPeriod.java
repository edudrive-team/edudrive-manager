package com.edudrive.planning.domain.model;

import com.edudrive.booking.domain.model.BookingException;
import java.time.OffsetDateTime;
import java.util.*;

/** Une plage réelle ; les créneaux sont calculés à la demande. */
public record InstructorPeriod(
    UUID id,
    UUID instructorId,
    OffsetDateTime startTime,
    OffsetDateTime endTime,
    Kind kind,
    Status status,
    String reason) {
  public enum Kind {
    AVAILABLE,
    UNAVAILABLE,
    LEAVE
  }

  public enum Status {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
  }

  public InstructorPeriod {
    Objects.requireNonNull(id);
    Objects.requireNonNull(instructorId);
    Objects.requireNonNull(startTime);
    Objects.requireNonNull(endTime);
    Objects.requireNonNull(kind);
    Objects.requireNonNull(status);
    if (!endTime.isAfter(startTime)) throw BookingException.invalid("La fin doit suivre le début.");
    if (kind != Kind.LEAVE && status == Status.PENDING)
      throw BookingException.invalid("Seul un congé peut être en attente.");
    if (kind != Kind.AVAILABLE && (reason == null || reason.isBlank()))
      throw BookingException.invalid("Le motif est obligatoire.");
    if (reason != null && reason.length() > 500) throw BookingException.invalid("Motif trop long.");
  }

  public InstructorPeriod withStatus(Status s) {
    return new InstructorPeriod(id, instructorId, startTime, endTime, kind, s, reason);
  }
}
