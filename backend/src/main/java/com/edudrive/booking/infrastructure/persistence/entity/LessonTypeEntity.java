package com.edudrive.booking.infrastructure.persistence.entity;

import com.edudrive.booking.domain.model.*;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "lesson_types")
public class LessonTypeEntity {
  @Id private UUID id;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(name = "license_category", nullable = false, length = 30)
  private String licenseCategory;

  @Column(name = "duration_minutes", nullable = false)
  private int durationMinutes;

  public LessonTypeEntity() {}

  public UUID getId() {
    return id;
  }

  public void setId(UUID v) {
    this.id = v;
  }

  public String getName() {
    return name;
  }

  public void setName(String v) {
    this.name = v;
  }

  public String getLicenseCategory() {
    return licenseCategory;
  }

  public void setLicenseCategory(String v) {
    this.licenseCategory = v;
  }

  public int getDurationMinutes() {
    return durationMinutes;
  }

  public void setDurationMinutes(int v) {
    this.durationMinutes = v;
  }
}
