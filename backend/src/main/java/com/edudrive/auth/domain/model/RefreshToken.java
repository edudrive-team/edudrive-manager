package com.edudrive.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Seule l'empreinte du jeton est conservée : une fuite de la base ne livre aucun jeton utilisable. */
public record RefreshToken(
    UUID id, UUID userId, String tokenHash, Instant expiresAt, Instant revokedAt) {

  public boolean isRevoked() {
    return revokedAt != null;
  }

  public boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }
}
