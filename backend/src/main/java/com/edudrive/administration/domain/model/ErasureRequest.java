package com.edudrive.administration.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Demande d'effacement (cahier §3.5.9) : l'élève demande, l'admin valide ou refuse. */
public record ErasureRequest(
    UUID id,
    UUID userId,
    Status status,
    String reason,
    Instant requestedAt,
    UUID decidedBy,
    Instant decidedAt,
    String decisionReason,
    long version) {

  public enum Status {
    REQUESTED,
    COMPLETED,
    REJECTED,
    CANCELLED
  }

  public static ErasureRequest open(UUID userId, String reason, Instant now) {
    return new ErasureRequest(UUID.randomUUID(), userId, Status.REQUESTED, reason, now, null, null, null, 0);
  }

  public boolean isOpen() {
    return status == Status.REQUESTED;
  }

  public ErasureRequest cancelled(Instant now) {
    return decided(Status.CANCELLED, null, now, null, reason);
  }

  public ErasureRequest rejected(UUID admin, String why, Instant now) {
    return decided(Status.REJECTED, admin, now, why, reason);
  }

  /** Le commentaire de l'élève est effacé avec le reste. */
  public ErasureRequest completed(UUID admin, Instant now) {
    return decided(Status.COMPLETED, admin, now, null, null);
  }

  private ErasureRequest decided(Status s, UUID by, Instant at, String why, String keptReason) {
    if (!isOpen()) throw new IllegalStateException("Demande déjà traitée");
    return new ErasureRequest(id, userId, s, keptReason, requestedAt, by, at, why, version);
  }
}
