package com.edudrive.packages.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "package_offers")
public class PackageOfferEntity {
  @Id private UUID id;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(name = "license_category", nullable = false, length = 30)
  private String licenseCategory;

  @Column(name = "driving_minutes", nullable = false)
  private int drivingMinutes;

  @Column(name = "mock_exams", nullable = false)
  private int mockExams;

  @Column(name = "validity_days", nullable = false)
  private int validityDays;

  @Column(nullable = false)
  private boolean active;

  protected PackageOfferEntity() {}

  public PackageOfferEntity(UUID id) {
    this.id = id;
  }

  public void set(
      String name, String licenseCategory, int drivingMinutes, int mockExams, int validityDays,
      boolean active) {
    this.name = name;
    this.licenseCategory = licenseCategory;
    this.drivingMinutes = drivingMinutes;
    this.mockExams = mockExams;
    this.validityDays = validityDays;
    this.active = active;
  }

  public UUID getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getLicenseCategory() {
    return licenseCategory;
  }

  public int getDrivingMinutes() {
    return drivingMinutes;
  }

  public int getMockExams() {
    return mockExams;
  }

  public int getValidityDays() {
    return validityDays;
  }

  public boolean isActive() {
    return active;
  }
}
