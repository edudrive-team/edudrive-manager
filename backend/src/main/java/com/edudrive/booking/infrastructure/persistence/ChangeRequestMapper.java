package com.edudrive.booking.infrastructure.persistence;

import com.edudrive.booking.domain.model.ChangeRequest;
import com.edudrive.booking.infrastructure.persistence.entity.ChangeRequestEntity;

public final class ChangeRequestMapper {
  private ChangeRequestMapper() {}

  public static ChangeRequest toDomain(ChangeRequestEntity e) {
    return new ChangeRequest(
        e.getId(),
        e.getLessonId(),
        e.getRequestedBy(),
        e.getAction(),
        e.getProposedStart(),
        e.getInstructorId(),
        e.getVehicleId(),
        e.getReason(),
        e.getExplanation(),
        e.getLessonVersion(),
        e.getStatus(),
        e.getDecisionCommandId(),
        e.getAccepted(),
        e.getDecisionReason());
  }

  public static ChangeRequestEntity toEntity(ChangeRequest m) {
    var e = new ChangeRequestEntity();
    e.setId(m.id());
    e.setLessonId(m.lessonId());
    e.setRequestedBy(m.requestedBy());
    e.setAction(m.action());
    e.setProposedStart(m.proposedStart());
    e.setInstructorId(m.instructorId());
    e.setVehicleId(m.vehicleId());
    e.setReason(m.reason());
    e.setExplanation(m.explanation());
    e.setLessonVersion(m.lessonVersion());
    e.setStatus(m.status());
    e.setDecisionCommandId(m.decisionCommandId());
    e.setAccepted(m.accepted());
    e.setDecisionReason(m.decisionReason());
    return e;
  }
}
