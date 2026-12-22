package com.edudrive.packages.infrastructure.persistence.entity;

import com.edudrive.packages.domain.model.PackageHold;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "package_holds")
public class PackageHoldEntity {
  @Id
  @Column(name = "lesson_id")
  private UUID lessonId;

  @Column(name = "student_package_id", nullable = false)
  private UUID studentPackageId;

  @Column(name = "held_minutes", nullable = false)
  private int heldMinutes;

  @Column(name = "overdraft_authorized", nullable = false)
  private boolean overdraftAuthorized;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private PackageHold.Status status;

  @Column(name = "settled_minutes")
  private Integer settledMinutes;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "closed_at")
  private Instant closedAt;

  protected PackageHoldEntity() {}

  public PackageHoldEntity(PackageHold h) {
    this.lessonId = h.lessonId();
    this.studentPackageId = h.studentPackageId();
    this.heldMinutes = h.heldMinutes();
    this.overdraftAuthorized = h.overdraftAuthorized();
    this.createdAt = h.createdAt();
    close(h);
  }

  public void close(PackageHold h) {
    this.status = h.status();
    this.settledMinutes = h.settledMinutes();
    this.closedAt = h.closedAt();
  }

  public PackageHold toDomain() {
    return new PackageHold(
        lessonId, studentPackageId, heldMinutes, overdraftAuthorized, status, settledMinutes,
        createdAt, closedAt);
  }
}
