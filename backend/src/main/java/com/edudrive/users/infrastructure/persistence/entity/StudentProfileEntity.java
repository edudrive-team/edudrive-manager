package com.edudrive.users.infrastructure.persistence.entity;

import com.edudrive.users.domain.model.StudentStatus;
import jakarta.persistence.*;
import java.util.UUID;

/** registration_date garde la valeur par défaut de la base à la création. */
@Entity
@Table(name = "student_profiles")
public class StudentProfileEntity {
  @Id
  @Column(name = "user_id")
  private UUID userId;

  @Column(name = "license_category", nullable = false, length = 30)
  private String licenseCategory;

  @Column(name = "referent_instructor_id")
  private UUID referentInstructorId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StudentStatus status = StudentStatus.ACTIVE;

  protected StudentProfileEntity() {}

  public StudentProfileEntity(UUID userId, String licenseCategory) {
    this.userId = userId;
    this.licenseCategory = licenseCategory;
  }

  public UUID getUserId() {
    return userId;
  }

  public String getLicenseCategory() {
    return licenseCategory;
  }

  public void setLicenseCategory(String licenseCategory) {
    this.licenseCategory = licenseCategory;
  }

  public void setStatus(StudentStatus status) {
    this.status = status;
  }

  public void setReferentInstructorId(UUID referentInstructorId) {
    this.referentInstructorId = referentInstructorId;
  }

  public UUID getReferentInstructorId() {
    return referentInstructorId;
  }

  public StudentStatus getStatus() {
    return status;
  }
}
