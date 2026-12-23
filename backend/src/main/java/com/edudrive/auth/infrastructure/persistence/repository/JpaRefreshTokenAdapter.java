package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.domain.model.RefreshToken;
import com.edudrive.auth.domain.port.RefreshTokenRepository;
import com.edudrive.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaRefreshTokenAdapter implements RefreshTokenRepository {
  private final SpringDataRefreshTokenRepository repository;

  public JpaRefreshTokenAdapter(SpringDataRefreshTokenRepository repository) {
    this.repository = repository;
  }

  @Override
  public void save(RefreshToken t) {
    repository.save(
        new RefreshTokenEntity(t.id(), t.userId(), t.tokenHash(), t.expiresAt(), t.revokedAt()));
  }

  @Override
  public Optional<RefreshToken> findForUpdate(String tokenHash) {
    return repository
        .findByTokenHash(tokenHash)
        .map(
            e ->
                new RefreshToken(
                    e.getId(),
                    e.getUserId(),
                    e.getTokenHash(),
                    e.getExpiresAt(),
                    e.getRevokedAt()));
  }

  @Override
  public void revoke(UUID id, Instant at) {
    repository.revoke(id, at);
  }

  @Override
  public void revokeAllOfUser(UUID userId, Instant at) {
    repository.revokeAllOfUser(userId, at);
  }
}
