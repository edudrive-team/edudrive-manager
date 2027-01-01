package com.edudrive.auth.infrastructure.persistence.entity;

import com.edudrive.auth.domain.model.CodePurpose;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "one_time_codes")
public class OneTimeCodeEntity {
  @Id private UUID id;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private CodePurpose purpose;

  @Column(name = "code_hash", nullable = false, length = 128)
  private String codeHash;

  @Column(name = "link_hash", length = 64)
  private String linkHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "used_at")
  private Instant usedAt;

  @Column(nullable = false)
  private int attempts;

  protected OneTimeCodeEntity() {}

  public OneTimeCodeEntity(
      UUID id,
      UUID userId,
      CodePurpose purpose,
      String codeHash,
      String linkHash,
      Instant expiresAt,
      int attempts) {
    this.id = id;
    this.userId = userId;
    this.purpose = purpose;
    this.codeHash = codeHash;
    this.linkHash = linkHash;
    this.expiresAt = expiresAt;
    this.attempts = attempts;
  }

  public UUID getId() {
    return id;
  }

  public UUID getUserId() {
    return userId;
  }

  public CodePurpose getPurpose() {
    return purpose;
  }

  public String getCodeHash() {
    return codeHash;
  }

  public String getLinkHash() {
    return linkHash;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public int getAttempts() {
    return attempts;
  }
}
