package com.edudrive.auth.infrastructure.persistence.repository;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.model.OneTimeCode;
import com.edudrive.auth.domain.port.OneTimeCodeRepository;
import com.edudrive.auth.infrastructure.persistence.entity.OneTimeCodeEntity;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaOneTimeCodeAdapter implements OneTimeCodeRepository {
  private final SpringDataOneTimeCodeRepository repository;

  public JpaOneTimeCodeAdapter(SpringDataOneTimeCodeRepository repository) {
    this.repository = repository;
  }

  @Override
  public void save(OneTimeCode c) {
    repository.save(
        new OneTimeCodeEntity(
            c.id(),
            c.userId(),
            c.purpose(),
            c.codeHash(),
            c.linkHash(),
            c.expiresAt(),
            c.attempts()));
  }

  @Override
  public Optional<OneTimeCode> findCurrent(UUID userId, CodePurpose purpose) {
    return repository
        .findFirstByUserIdAndPurposeAndUsedAtIsNullOrderByExpiresAtDesc(userId, purpose)
        .map(
            e ->
                new OneTimeCode(
                    e.getId(),
                    e.getUserId(),
                    e.getPurpose(),
                    e.getCodeHash(),
                    e.getLinkHash(),
                    e.getExpiresAt(),
                    e.getAttempts()));
  }

  @Override
  public Optional<UUID> findUserByLink(String linkHash) {
    return repository.findByLinkHash(linkHash).map(OneTimeCodeEntity::getUserId);
  }

  @Override
  public long countExpiringAfter(UUID userId, CodePurpose purpose, Instant instant) {
    return repository.countByUserIdAndPurposeAndExpiresAtAfter(userId, purpose, instant);
  }

  @Override
  public void addFailedAttempt(UUID id) {
    repository.addFailedAttempt(id);
  }

  @Override
  public void closeAll(UUID userId, CodePurpose purpose, Instant at) {
    repository.closeAll(userId, purpose, at);
  }
}
