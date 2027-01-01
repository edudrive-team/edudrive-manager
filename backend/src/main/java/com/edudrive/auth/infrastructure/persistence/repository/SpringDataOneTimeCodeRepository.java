package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.infrastructure.persistence.entity.OneTimeCodeEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataOneTimeCodeRepository extends JpaRepository<OneTimeCodeEntity, UUID> {
  Optional<OneTimeCodeEntity> findFirstByUserIdAndPurposeAndUsedAtIsNullOrderByExpiresAtDesc(
      UUID userId, CodePurpose purpose);

  Optional<OneTimeCodeEntity> findByLinkHash(String linkHash);

  long countByUserIdAndPurposeAndExpiresAtAfter(UUID userId, CodePurpose purpose, Instant instant);

  @Modifying
  @Query("update OneTimeCodeEntity c set c.attempts = c.attempts + 1 where c.id = :id")
  void addFailedAttempt(UUID id);

  @Modifying
  @Query(
      "update OneTimeCodeEntity c set c.usedAt = :at"
          + " where c.userId = :userId and c.purpose = :purpose and c.usedAt is null")
  void closeAll(UUID userId, CodePurpose purpose, Instant at);
}
