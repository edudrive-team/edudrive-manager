class InstructorPeriod {
  const InstructorPeriod({
    required this.id,
    required this.instructorId,
    required this.start,
    required this.end,
    required this.kind,
    required this.status,
    this.reason,
  });
  final String id, instructorId, kind, status;
  final DateTime start, end;
  final String? reason;
}

class WaitEntry {
  const WaitEntry({
    required this.id,
    required this.studentId,
    required this.typeId,
    required this.from,
    required this.to,
    required this.createdAt,
    required this.status,
    this.instructorId,
    this.vehicleId,
  });
  final String id, studentId, typeId, status;
  final DateTime from, to, createdAt;
  final String? instructorId, vehicleId;
}

class FlashOffer {
  const FlashOffer({
    required this.id,
    required this.typeId,
    required this.instructorId,
    required this.vehicleId,
    required this.start,
    required this.end,
    required this.expiresAt,
    required this.status,
    required this.version,
    this.invitationExpiresAt,
  });
  final String id, typeId, instructorId, vehicleId, status;
  final DateTime start, end, expiresAt;
  final DateTime? invitationExpiresAt;
  final int version;
  DateTime get deadline => invitationExpiresAt ?? expiresAt;
}

class PracticalSession {
  const PracticalSession({
    required this.id,
    required this.category,
    required this.instructorId,
    required this.vehicleId,
    required this.start,
    required this.end,
    required this.capacity,
    required this.location,
    required this.status,
    required this.version,
  });
  final String id, category, instructorId, vehicleId, location, status;
  final DateTime start, end;
  final int capacity, version;
}

class ExamRegistration {
  const ExamRegistration({
    required this.id,
    required this.sessionId,
    required this.studentId,
    required this.status,
    required this.createdAt,
  });
  final String id, sessionId, studentId, status;
  final DateTime createdAt;
}
