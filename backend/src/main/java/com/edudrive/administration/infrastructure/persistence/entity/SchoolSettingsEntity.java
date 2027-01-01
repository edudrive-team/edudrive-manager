package com.edudrive.administration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "school_settings")
public class SchoolSettingsEntity {
  public static final short SINGLE_ROW = 1;

  @Id private short id;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(length = 255)
  private String address;

  @Column(length = 20)
  private String phone;

  @Column(length = 255)
  private String email;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "opening_hours", nullable = false)
  private Map<String, List<Map<String, String>>> openingHours;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "required_documents", nullable = false)
  private List<String> requiredDocuments;

  @Column(name = "low_balance_minutes", nullable = false)
  private int lowBalanceMinutes;

  @Column(name = "expiring_within_days", nullable = false)
  private int expiringWithinDays;

  /** Coordonnées gardées en nombres JSON. */
  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "meeting_points", nullable = false)
  private List<Map<String, Object>> meetingPoints;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "reminder_days", nullable = false)
  private List<Integer> reminderDays;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by")
  private UUID updatedBy;

  @Version private long version;

  protected SchoolSettingsEntity() {}

  public void set(
      String name, String address, String phone, String email,
      Map<String, List<Map<String, String>>> openingHours, List<String> requiredDocuments,
      int lowBalanceMinutes, int expiringWithinDays, List<Map<String, Object>> meetingPoints,
      List<Integer> reminderDays, Instant updatedAt, UUID updatedBy) {
    this.name = name;
    this.address = address;
    this.phone = phone;
    this.email = email;
    this.openingHours = openingHours;
    this.requiredDocuments = requiredDocuments;
    this.lowBalanceMinutes = lowBalanceMinutes;
    this.expiringWithinDays = expiringWithinDays;
    this.meetingPoints = meetingPoints;
    this.reminderDays = reminderDays;
    this.updatedAt = updatedAt;
    this.updatedBy = updatedBy;
  }

  public String getName() { return name; }
  public String getAddress() { return address; }
  public String getPhone() { return phone; }
  public String getEmail() { return email; }
  public Map<String, List<Map<String, String>>> getOpeningHours() { return openingHours; }
  public List<String> getRequiredDocuments() { return requiredDocuments; }
  public int getLowBalanceMinutes() { return lowBalanceMinutes; }
  public int getExpiringWithinDays() { return expiringWithinDays; }
  public List<Map<String, Object>> getMeetingPoints() { return meetingPoints; }
  public List<Integer> getReminderDays() { return reminderDays; }
  public Instant getUpdatedAt() { return updatedAt; }
  public UUID getUpdatedBy() { return updatedBy; }
  public long getVersion() { return version; }
}
