package com.edudrive.planning.infrastructure.persistence;

import com.edudrive.planning.domain.model.InstructorPeriod;
import com.edudrive.planning.infrastructure.persistence.entity.InstructorPeriodEntity;

public final class InstructorPeriodMapper {
  private InstructorPeriodMapper() {}

  public static InstructorPeriod toDomain(InstructorPeriodEntity e) {
    return new InstructorPeriod(
        e.getId(),
        e.getInstructorId(),
        e.getStartTime(),
        e.getEndTime(),
        e.getKind(),
        e.getStatus(),
        e.getReason());
  }

  public static InstructorPeriodEntity toEntity(InstructorPeriod m) {
    var e = new InstructorPeriodEntity();
    e.setId(m.id());
    e.setInstructorId(m.instructorId());
    e.setStartTime(m.startTime());
    e.setEndTime(m.endTime());
    e.setKind(m.kind());
    e.setStatus(m.status());
    e.setReason(m.reason());
    return e;
  }
}
