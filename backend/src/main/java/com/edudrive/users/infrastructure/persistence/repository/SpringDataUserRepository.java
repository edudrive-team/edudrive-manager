package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.infrastructure.persistence.entity.UserEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataUserRepository extends JpaRepository<UserEntity, UUID> {
  /** lower() des deux côtés pour utiliser l'index unique users_email_unique. */
  @Query("select u from UserEntity u where lower(u.email) = lower(:email)")
  Optional<UserEntity> findByEmail(String email);

  Optional<UserEntity> findByPhone(String phone);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from UserEntity u where u.id = :id")
  Optional<UserEntity> findForUpdate(UUID id);

  @Modifying
  @Query(
      "update UserEntity u set u.failedLoginAttempts = :attempts, u.lockedUntil = :lockedUntil"
          + " where u.id = :id")
  void updateLoginGuard(UUID id, int attempts, Instant lockedUntil);
}
