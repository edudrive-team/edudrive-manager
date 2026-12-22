class BookingDraft {
  const BookingDraft({
    required this.typeId,
    required this.studentId,
    required this.start,
    required this.instructorId,
    required this.vehicleId,
    this.confirm = true,
    this.allowOverdraft = false,
  });
  final String typeId, studentId, instructorId, vehicleId;
  final DateTime start;
  final bool confirm, allowOverdraft;
}

class LessonEdit {
  const LessonEdit({
    required this.lessonId,
    required this.version,
    required this.action,
    this.start,
    this.instructorId,
    this.vehicleId,
    this.reason = 'PERSONAL',
    this.explanation = '',
    this.justified = false,
    this.allowOverdraft = false,
  });
  final String lessonId, action, reason, explanation;
  final int version;
  final DateTime? start;
  final String? instructorId, vehicleId;
  final bool justified, allowOverdraft;
}

class SlotQuery {
  const SlotQuery({
    required this.date,
    required this.typeId,
    required this.studentId,
    this.instructorId,
    this.vehicleId,
    this.durationMinutes,
  });
  final String date, typeId, studentId;
  final String? instructorId, vehicleId;
  final int? durationMinutes;
}

class RecommendationQuery {
  const RecommendationQuery({
    required this.studentId,
    required this.typeId,
    required this.fromDate,
    required this.instructors,
    required this.vehicles,
    this.days = 3,
    this.limit = 10,
    this.preferredInstructorId,
    this.preferredTime,
  });
  final String studentId, typeId, fromDate;
  final List<String> instructors, vehicles;
  final int days, limit;
  final String? preferredInstructorId, preferredTime;
}

class CalendarQuery {
  const CalendarQuery({
    required this.start,
    required this.end,
    this.studentId,
    this.instructorId,
    this.vehicleId,
  });
  final DateTime start, end;
  final String? studentId, instructorId, vehicleId;
}
