package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.model.OneTimeCode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface OneTimeCodeRepository {
  void save(OneTimeCode code);

  /** Dernier code ni utilisé ni remplacé, éventuellement expiré. */
  Optional<OneTimeCode> findCurrent(UUID userId, CodePurpose purpose);

  /** Titulaire d'un lien, même utilisé ou expiré : l'appelant vérifie ensuite sous verrou. */
  Optional<UUID> findUserByLink(String linkHash);

  long countExpiringAfter(UUID userId, CodePurpose purpose, Instant instant);

  void addFailedAttempt(UUID id);

  /** Rend inutilisables tous les codes de cet usage : code consommé ou remplacé. */
  void closeAll(UUID userId, CodePurpose purpose, Instant at);
}
