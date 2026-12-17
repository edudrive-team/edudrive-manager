package com.edudrive.booking.infrastructure.persistence;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.infrastructure.persistence.entity.*;

public final class LessonMapper {
  private LessonMapper() {}

  public static Lesson toDomain(LessonEntity e) {
    // Le catalogue actuel ne doit pas remplacer les valeurs figées de la leçon.
    var t =
        new LessonType(
            e.getLessonType().getId(),
            e.getTypeName(),
            e.getLicenseCategory(),
            e.getDurationMinutes());
    return new Lesson(
        e.getId(),
        t,
        e.getStartTime(),
        e.getEndTime(),
        e.getStatus(),
        e.getStudentId(),
        e.getInstructorId(),
        e.getVehicleId(),
        e.getActualStartTime(),
        e.getActualEndTime(),
        e.getVersion() == null ? -1 : e.getVersion());
  }

  public static LessonEntity toEntity(Lesson m, LessonTypeEntity ref) {
    var e = new LessonEntity();
    e.setId(m.getId());
    e.setLessonType(ref);
    e.setTypeName(m.getLessonType().getName());
    e.setLicenseCategory(m.getLessonType().getLicenseCategory());
    e.setDurationMinutes(m.getLessonType().getDurationMinutes());
    e.setStartTime(m.getStartTime());
    e.setEndTime(m.getEndTime());
    e.setStatus(m.getStatus());
    e.setStudentId(m.getStudentId());
    e.setInstructorId(m.getInstructorId());
    e.setVehicleId(m.getVehicleId());
    e.setActualStartTime(m.getActualStartTime());
    e.setActualEndTime(m.getActualEndTime());
    e.setVersion(m.getVersion() < 0 ? null : m.getVersion());
    return e;
  }
}
