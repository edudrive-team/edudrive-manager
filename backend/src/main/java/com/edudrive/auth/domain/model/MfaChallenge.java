package com.edudrive.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Défi de second facteur : VERIFY (TOTP actif) ou ENROLL (activation obligatoire). */
public record MfaChallenge(UUID id, UUID userId, Purpose purpose, Instant expiresAt, Instant usedAt) {
  public enum Purpose {
    VERIFY,
    ENROLL
  }

  public boolean usableAt(Instant now) {
    return usedAt == null && now.isBefore(expiresAt);
  }
}
