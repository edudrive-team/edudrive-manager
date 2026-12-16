package com.edudrive.booking.web.dto;

import static com.edudrive.booking.web.dto.BookingDtos.*;

import com.edudrive.booking.domain.model.*;

public final class BookingDtoMapper {
  private BookingDtoMapper() {}

  public static TypeView type(LessonType t) {
    return new TypeView(t.getId(), t.getName(), t.getLicenseCategory(), t.getDurationMinutes());
  }

  public static LessonView lesson(Lesson l) {
    return new LessonView(
        l.getId(),
        type(l.getLessonType()),
        l.getStartTime(),
        l.getEndTime(),
        l.getStatus(),
        l.getStudentId(),
        l.getInstructorId(),
        l.getVehicleId(),
        l.getActualStartTime(),
        l.getActualEndTime(),
        l.getVersion());
  }

  public static ChangeView change(ChangeRequest r) {
    return new ChangeView(
        r.id(),
        r.lessonId(),
        r.requestedBy(),
        r.action(),
        r.proposedStart(),
        r.instructorId(),
        r.vehicleId(),
        r.reason(),
        r.explanation(),
        r.lessonVersion(),
        r.status(),
        r.decisionReason());
  }
}
