package com.edudrive.planning.infrastructure.persistence.entity;

import com.edudrive.booking.domain.model.*;
import com.edudrive.planning.domain.model.InstructorPeriod;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "instructor_periods")
public class InstructorPeriodEntity {
  @Id private UUID id;

  @Column(name = "instructor_id", nullable = false)
  private UUID instructorId;

  @Column(name = "start_time", nullable = false)
  private OffsetDateTime startTime;

  @Column(name = "end_time", nullable = false)
  private OffsetDateTime endTime;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private InstructorPeriod.Kind kind;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private InstructorPeriod.Status status;

  @Column(length = 500)
  private String reason;

  public InstructorPeriodEntity() {}

  public UUID getId() {
    return id;
  }

  public void setId(UUID v) {
    this.id = v;
  }

  public UUID getInstructorId() {
    return instructorId;
  }

  public void setInstructorId(UUID v) {
    this.instructorId = v;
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

  public InstructorPeriod.Kind getKind() {
    return kind;
  }

  public void setKind(InstructorPeriod.Kind v) {
    this.kind = v;
  }

  public InstructorPeriod.Status getStatus() {
    return status;
  }

  public void setStatus(InstructorPeriod.Status v) {
    this.status = v;
  }

  public String getReason() {
    return reason;
  }

  public void setReason(String v) {
    this.reason = v;
  }
}
