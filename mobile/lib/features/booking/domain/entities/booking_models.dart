enum LessonStatus {
  requested,
  scheduled,
  confirmed,
  inProgress,
  completed,
  cancelled,
  absent,
  unknown,
}

class LessonType {
  const LessonType({
    required this.id,
    required this.name,
    required this.category,
    required this.durationMinutes,
  });
  final String id, name, category;
  final int durationMinutes;
}

class Lesson {
  const Lesson({
    required this.id,
    required this.type,
    required this.start,
    required this.end,
    required this.status,
    required this.studentId,
    required this.version,
    this.instructorId,
    this.vehicleId,
    this.actualStart,
    this.actualEnd,
  });
  final String id, studentId;
  final LessonType type;
  final DateTime start, end;
  final LessonStatus status;
  final String? instructorId, vehicleId;
  final DateTime? actualStart, actualEnd;
  final int version;
}

class Slot {
  const Slot({
    required this.typeId,
    required this.instructorId,
    required this.start,
    required this.end,
    this.vehicleId,
  });
  final String typeId, instructorId;
  final String? vehicleId;
  final DateTime start, end;
}

class Recommendation {
  const Recommendation({
    required this.slot,
    required this.score,
    required this.reasons,
    required this.ruleVersion,
    this.meetingPlaceId,
    this.distanceKm,
  });
  final Slot slot;
  final int score;
  final List<String> reasons;
  final String ruleVersion;
  final String? meetingPlaceId;
  final double? distanceKm;
}

class ChangeRequest {
  const ChangeRequest({
    required this.id,
    required this.lessonId,
    required this.action,
    required this.reason,
    required this.explanation,
    required this.status,
    required this.lessonVersion,
    this.proposedStart,
    this.instructorId,
    this.vehicleId,
    this.decisionReason,
  });
  final String id, lessonId, action, reason, explanation, status;
  final int lessonVersion;
  final String? instructorId, vehicleId, decisionReason;
  final DateTime? proposedStart;
}
