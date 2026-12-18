package com.edudrive.packages.infrastructure.persistence.entity;

import com.edudrive.packages.domain.model.PackageStatus;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "student_packages")
public class StudentPackageEntity {
  @Id private UUID id;

  @Column(name = "student_id", nullable = false)
  private UUID studentId;

  @Column(name = "offer_id", nullable = false)
  private UUID offerId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private PackageStatus status;

  @Column(name = "starts_on", nullable = false)
  private LocalDate startsOn;

  @Column(name = "expires_on", nullable = false)
  private LocalDate expiresOn;

  @Column(name = "total_minutes", nullable = false)
  private int totalMinutes;

  @Column(name = "held_minutes", nullable = false)
  private int heldMinutes;

  @Column(name = "consumed_minutes", nullable = false)
  private int consumedMinutes;

  @Column(name = "total_mock_exams", nullable = false)
  private int totalMockExams;

  @Column(name = "used_mock_exams", nullable = false)
  private int usedMockExams;

  @Version private long version;

  protected StudentPackageEntity() {}

  public StudentPackageEntity(UUID id, UUID studentId, UUID offerId) {
    this.id = id;
    this.studentId = studentId;
    this.offerId = offerId;
  }

  public void set(
      PackageStatus status, LocalDate startsOn, LocalDate expiresOn, int totalMinutes,
      int heldMinutes, int consumedMinutes, int totalMockExams, int usedMockExams) {
    this.status = status;
    this.startsOn = startsOn;
    this.expiresOn = expiresOn;
    this.totalMinutes = totalMinutes;
    this.heldMinutes = heldMinutes;
    this.consumedMinutes = consumedMinutes;
    this.totalMockExams = totalMockExams;
    this.usedMockExams = usedMockExams;
  }

  public UUID getId() {
    return id;
  }

  public UUID getStudentId() {
    return studentId;
  }

  public UUID getOfferId() {
    return offerId;
  }

  public PackageStatus getStatus() {
    return status;
  }

  public LocalDate getStartsOn() {
    return startsOn;
  }

  public LocalDate getExpiresOn() {
    return expiresOn;
  }

  public int getTotalMinutes() {
    return totalMinutes;
  }

  public int getHeldMinutes() {
    return heldMinutes;
  }

  public int getConsumedMinutes() {
    return consumedMinutes;
  }

  public int getTotalMockExams() {
    return totalMockExams;
  }

  public int getUsedMockExams() {
    return usedMockExams;
  }

  public long getVersion() {
    return version;
  }
}
