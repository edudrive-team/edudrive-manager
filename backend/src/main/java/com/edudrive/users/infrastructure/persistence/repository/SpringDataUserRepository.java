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

  @Query(
      value =
          "select exists (select 1 from instructor_categories"
              + " where instructor_id = :id and license_category = :category)",
      nativeQuery = true)
  boolean teaches(UUID id, String category);

  @Query(
      value = "select exists (select 1 from users where id = :id and invited_at is not null)",
      nativeQuery = true)
  boolean invited(UUID id);

  @Query(value = "select has_password from users where id = :id", nativeQuery = true)
  boolean hasPassword(UUID id);

  @Modifying
  @Query("update UserEntity u set u.hasPassword = false where u.id = :id")
  void forgetPassword(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from UserEntity u where u.id = :id")
  Optional<UserEntity> findForUpdate(UUID id);

  @Modifying
  @Query(
      "update UserEntity u set u.failedLoginAttempts = :attempts, u.lockedUntil = :lockedUntil"
          + " where u.id = :id")
  void updateLoginGuard(UUID id, int attempts, Instant lockedUntil);

  @Modifying
  @Query(
      "update UserEntity u set u.passwordHash = :passwordHash, u.firstName = :firstName,"
          + " u.lastName = :lastName, u.hasPassword = true"
          + " where u.id = :id and u.status = com.edudrive.users.domain.model.UserStatus.PENDING")
  void updatePending(UUID id, String passwordHash, String firstName, String lastName);

  @Modifying
  @Query("update UserEntity u set u.passwordHash = :passwordHash, u.hasPassword = true where u.id = :id")
  void updatePassword(UUID id, String passwordHash);

  @Modifying
  @Query(
      "update UserEntity u set u.status = com.edudrive.users.domain.model.UserStatus.ACTIVE,"
          + " u.unverified = false"
          + " where u.id = :id and u.status = com.edudrive.users.domain.model.UserStatus.PENDING")
  void activate(UUID id);

  /** Code, profil et jetons suivent par ON DELETE CASCADE. */
  @Modifying
  @Query(
      "delete from UserEntity u"
          + " where u.id = :id and u.status = com.edudrive.users.domain.model.UserStatus.PENDING")
  void deletePending(UUID id);
}
