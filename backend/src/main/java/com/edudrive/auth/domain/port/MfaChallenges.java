package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.MfaChallenge;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface MfaChallenges {
  void create(MfaChallenge challenge, String tokenHash, Instant createdAt);

  Optional<MfaChallenge> findByTokenHash(String tokenHash);

  /** Consomme le défi s'il est encore inutilisé et valide ; false sinon (usage unique). */
  boolean markUsed(UUID id, Instant now);
}
