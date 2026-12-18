class PeriodDraft {
  const PeriodDraft({
    required this.instructorId,
    required this.start,
    required this.end,
    required this.kind,
    this.reason,
  });
  final String instructorId, kind;
  final DateTime start, end;
  final String? reason;
}

class WaitDraft {
  const WaitDraft({
    required this.studentId,
    required this.typeId,
    required this.from,
    required this.to,
    this.instructorId,
    this.vehicleId,
  });
  final String studentId, typeId;
  final String? instructorId, vehicleId;
  final DateTime from, to;
}

class ExamDraft {
  const ExamDraft({
    required this.category,
    required this.instructorId,
    required this.vehicleId,
    required this.start,
    required this.end,
    required this.capacity,
    required this.location,
  });
  final String category, instructorId, vehicleId, location;
  final DateTime start, end;
  final int capacity;
}
