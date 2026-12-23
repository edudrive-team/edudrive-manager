package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {
  void save(RefreshToken token);

  /** Verrouille la ligne jusqu'à la fin de la transaction : un jeton ne sert qu'une fois. */
  Optional<RefreshToken> findForUpdate(String tokenHash);

  void revoke(UUID id, Instant at);

  void revokeAllOfUser(UUID userId, Instant at);
}
