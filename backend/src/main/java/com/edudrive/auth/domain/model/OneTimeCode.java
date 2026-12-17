package com.edudrive.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Code envoyé à l'utilisateur ; seule son empreinte est conservée. */
public record OneTimeCode(
    UUID id, UUID userId, CodePurpose purpose, String codeHash, Instant expiresAt, int attempts) {

  public boolean isUsable(Instant now, int maxAttempts) {
    return now.isBefore(expiresAt) && attempts < maxAttempts;
  }
}
