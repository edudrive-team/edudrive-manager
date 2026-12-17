package com.edudrive.users.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.util.UUID;

/** registration_date et status gardent la valeur par défaut de la base à la création. */
@Entity
@Table(name = "student_profiles")
public class StudentProfileEntity {
  @Id
  @Column(name = "user_id")
  private UUID userId;

  @Column(name = "license_category", nullable = false, length = 30)
  private String licenseCategory;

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
}
