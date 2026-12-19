package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataRefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

  @Modifying
  @Query(
      "update RefreshTokenEntity t set t.revokedAt = :at"
          + " where t.id = :id and t.revokedAt is null")
  void revoke(UUID id, Instant at);

  @Modifying
  @Query(
      "update RefreshTokenEntity t set t.revokedAt = :at"
          + " where t.userId = :userId and t.revokedAt is null")
  void revokeAllOfUser(UUID userId, Instant at);
}
