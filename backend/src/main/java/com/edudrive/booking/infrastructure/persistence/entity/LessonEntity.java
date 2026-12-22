package com.edudrive.booking.infrastructure.persistence.entity;

import com.edudrive.booking.domain.model.*;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "lessons")
public class LessonEntity {
  @Id private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "lesson_type_id", nullable = false)
  private LessonTypeEntity lessonType;

  @Column(name = "type_name", nullable = false, length = 120)
  private String typeName;

  @Column(name = "license_category", nullable = false, length = 30)
  private String licenseCategory;

  @Column(name = "duration_minutes", nullable = false)
  private int durationMinutes;

  @Column(name = "start_time", nullable = false)
  private OffsetDateTime startTime;

  @Column(name = "end_time", nullable = false)
  private OffsetDateTime endTime;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private LessonStatus status;

  @Column(name = "student_id", nullable = false)
  private UUID studentId;

  @Column(name = "instructor_id")
  private UUID instructorId;

  @Column(name = "vehicle_id")
  private UUID vehicleId;

  @Column(name = "actual_start_time")
  private OffsetDateTime actualStartTime;

  @Column(name = "actual_end_time")
  private OffsetDateTime actualEndTime;

  @Version private Long version;

  public LessonEntity() {}

  public UUID getId() {
    return id;
  }

  public void setId(UUID v) {
    this.id = v;
  }

  public LessonTypeEntity getLessonType() {
    return lessonType;
  }

  public void setLessonType(LessonTypeEntity v) {
    this.lessonType = v;
  }

  public String getTypeName() {
    return typeName;
  }

  public void setTypeName(String v) {
    this.typeName = v;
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

  public OffsetDateTime getStartTime() {
    return startTime;
  }

  public void setStartTime(OffsetDateTime v) {
    this.startTime = v;
  }

  public OffsetDateTime getEndTime() {
    return endTime;
  }

  public void setEndTime(OffsetDateTime v) {
    this.endTime = v;
  }

  public LessonStatus getStatus() {
    return status;
  }

  public void setStatus(LessonStatus v) {
    this.status = v;
  }

  public UUID getStudentId() {
    return studentId;
  }

  public void setStudentId(UUID v) {
    this.studentId = v;
  }

  public UUID getInstructorId() {
    return instructorId;
  }

  public void setInstructorId(UUID v) {
    this.instructorId = v;
  }

  public UUID getVehicleId() {
    return vehicleId;
  }

  public void setVehicleId(UUID v) {
    this.vehicleId = v;
  }

  public OffsetDateTime getActualStartTime() {
    return actualStartTime;
  }

  public void setActualStartTime(OffsetDateTime v) {
    this.actualStartTime = v;
  }

  public OffsetDateTime getActualEndTime() {
    return actualEndTime;
  }

  public void setActualEndTime(OffsetDateTime v) {
    this.actualEndTime = v;
  }

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long v) {
    this.version = v;
  }
}
