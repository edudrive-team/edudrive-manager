package com.edudrive.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Code envoyé à l'utilisateur ; seule son empreinte est conservée.
 *
 * @param linkHash empreinte du jeton du lien équivalent au code, ou null s'il n'y en a pas
 */
public record OneTimeCode(
    UUID id,
    UUID userId,
    CodePurpose purpose,
    String codeHash,
    String linkHash,
    Instant expiresAt,
    int attempts) {

  public boolean isUsable(Instant now, int maxAttempts) {
    return now.isBefore(expiresAt) && attempts < maxAttempts;
  }
}
