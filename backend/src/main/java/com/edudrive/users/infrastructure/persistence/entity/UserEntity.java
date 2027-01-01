package com.edudrive.users.infrastructure.persistence.entity;

import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserEntity {
  @Id private UUID id;

  private String email;

  @Column(length = 20)
  private String phone;

  @Column(name = "password_hash", nullable = false, length = 100)
  private String passwordHash;

  @Column(name = "first_name", nullable = false, length = 100)
  private String firstName;

  @Column(name = "last_name", nullable = false, length = 100)
  private String lastName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private UserRole role;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private UserStatus status;

  @Column(name = "failed_login_attempts", nullable = false)
  private int failedLoginAttempts;

  @Column(name = "locked_until")
  private Instant lockedUntil;

  /** Aucun contact confirmé : le compte ne peut pas être activé à la main. */
  @Column(nullable = false)
  private boolean unverified;

  /** Faux : compte ouvert avec Google, sans mot de passe choisi par son titulaire. */
  @Column(name = "has_password", nullable = false)
  private boolean hasPassword = true;

  /** Laissée à la base à la création (DEFAULT now()), mise à jour à chaque modification. */
  @Column(name = "updated_at", insertable = false)
  private Instant updatedAt;

  /** Verrou optimiste : deux secrétaires ne s'écrasent pas sans le savoir. */
  @Version private long version;

  protected UserEntity() {}

  public UserEntity(
      UUID id,
      String email,
      String phone,
      String passwordHash,
      String firstName,
      String lastName,
      UserRole role,
      UserStatus status) {
    this.id = id;
    this.email = email;
    this.phone = phone;
    this.passwordHash = passwordHash;
    this.firstName = firstName;
    this.lastName = lastName;
    this.role = role;
    this.status = status;
    this.unverified = status == UserStatus.PENDING;
  }

  public UUID getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getPhone() {
    return phone;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }

  public UserRole getRole() {
    return role;
  }

  public UserStatus getStatus() {
    return status;
  }

  public int getFailedLoginAttempts() {
    return failedLoginAttempts;
  }

  public Instant getLockedUntil() {
    return lockedUntil;
  }

  public long getVersion() {
    return version;
  }

  public void update(
      String firstName, String lastName, String email, String phone, Instant now) {
    this.firstName = firstName;
    this.lastName = lastName;
    this.email = email;
    this.phone = phone;
    this.updatedAt = now;
  }

  public void changeStatus(UserStatus status, Instant now) {
    this.status = status;
    this.updatedAt = now;
  }

  /** Force une nouvelle version quand seul le profil élève change. */
  public void touch(Instant now) {
    this.updatedAt = now;
  }
}
