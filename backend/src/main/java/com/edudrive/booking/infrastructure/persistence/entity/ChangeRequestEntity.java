package com.edudrive.booking.infrastructure.persistence.entity;

import com.edudrive.booking.domain.model.*;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "lesson_change_requests")
public class ChangeRequestEntity {
  @Id private UUID id;

  @Column(name = "lesson_id", nullable = false)
  private UUID lessonId;

  @Column(name = "requested_by", nullable = false)
  private UUID requestedBy;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ChangeRequest.Action action;

  @Column(name = "proposed_start")
  private OffsetDateTime proposedStart;

  @Column(name = "instructor_id")
  private UUID instructorId;

  @Column(name = "vehicle_id")
  private UUID vehicleId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private ChangeRequest.Reason reason;

  @Column(length = 500)
  private String explanation;

  @Column(name = "lesson_version", nullable = false)
  private long lessonVersion;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ChangeRequest.Status status;

  @Column(name = "decision_command_id")
  private UUID decisionCommandId;

  private Boolean accepted;

  @Column(name = "decision_reason", length = 500)
  private String decisionReason;

  public ChangeRequestEntity() {}

  public UUID getId() {
    return id;
  }

  public void setId(UUID v) {
    this.id = v;
  }

  public UUID getLessonId() {
    return lessonId;
  }

  public void setLessonId(UUID v) {
    this.lessonId = v;
  }

  public UUID getRequestedBy() {
    return requestedBy;
  }

  public void setRequestedBy(UUID v) {
    this.requestedBy = v;
  }

  public ChangeRequest.Action getAction() {
    return action;
  }

  public void setAction(ChangeRequest.Action v) {
    this.action = v;
  }

  public OffsetDateTime getProposedStart() {
    return proposedStart;
  }

  public void setProposedStart(OffsetDateTime v) {
    this.proposedStart = v;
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

  public ChangeRequest.Reason getReason() {
    return reason;
  }

  public void setReason(ChangeRequest.Reason v) {
    this.reason = v;
  }

  public String getExplanation() {
    return explanation;
  }

  public void setExplanation(String v) {
    this.explanation = v;
  }

  public long getLessonVersion() {
    return lessonVersion;
  }

  public void setLessonVersion(long v) {
    this.lessonVersion = v;
  }

  public ChangeRequest.Status getStatus() {
    return status;
  }

  public void setStatus(ChangeRequest.Status v) {
    this.status = v;
  }

  public UUID getDecisionCommandId() {
    return decisionCommandId;
  }

  public void setDecisionCommandId(UUID v) {
    this.decisionCommandId = v;
  }

  public Boolean getAccepted() {
    return accepted;
  }

  public void setAccepted(Boolean v) {
    this.accepted = v;
  }

  public String getDecisionReason() {
    return decisionReason;
  }

  public void setDecisionReason(String v) {
    this.decisionReason = v;
  }
}
