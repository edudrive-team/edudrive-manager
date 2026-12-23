package com.edudrive.booking.infrastructure.persistence;

import com.edudrive.booking.domain.model.LessonType;
import com.edudrive.booking.infrastructure.persistence.entity.LessonTypeEntity;

public final class LessonTypeMapper {
  private LessonTypeMapper() {}

  public static LessonType toDomain(LessonTypeEntity e) {
    return new LessonType(e.getId(), e.getName(), e.getLicenseCategory(), e.getDurationMinutes());
  }

  public static LessonTypeEntity toEntity(LessonType m) {
    var e = new LessonTypeEntity();
    e.setId(m.getId());
    e.setName(m.getName());
    e.setLicenseCategory(m.getLicenseCategory());
    e.setDurationMinutes(m.getDurationMinutes());
    return e;
  }
}
