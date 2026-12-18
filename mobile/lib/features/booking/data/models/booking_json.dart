import '../../domain/entities/booking_models.dart';

Map<String, dynamic> objectJson(dynamic value) {
  if (value is! Map<String, dynamic>) {
    throw const FormatException('Objet JSON attendu.');
  }
  return value;
}

String textJson(Map<String, dynamic> value, String key) {
  if (value[key] is! String) {
    throw FormatException('Champ texte manquant : $key');
  }
  return value[key] as String;
}

int intJson(Map<String, dynamic> value, String key) {
  if (value[key] is! int) throw FormatException('Champ entier manquant : $key');
  return value[key] as int;
}

DateTime instantJson(Map<String, dynamic> value, String key) {
  final text = textJson(value, key);
  if (!RegExp(r'(Z|[+-]\d{2}:\d{2})$').hasMatch(text)) {
    throw const FormatException('Décalage horaire absent.');
  }
  return DateTime.parse(text).toUtc();
}

LessonType typeFromJson(dynamic input) {
  final j = objectJson(input);
  return LessonType(
    id: textJson(j, 'id'),
    name: textJson(j, 'name'),
    category: textJson(j, 'licenseCategory'),
    durationMinutes: intJson(j, 'durationMinutes'),
  );
}

Lesson lessonFromJson(dynamic input) {
  final j = objectJson(input);
  final status = switch (textJson(j, 'status')) {
    'REQUESTED' => LessonStatus.requested,
    'SCHEDULED' => LessonStatus.scheduled,
    'CONFIRMED' => LessonStatus.confirmed,
    'IN_PROGRESS' => LessonStatus.inProgress,
    'COMPLETED' => LessonStatus.completed,
    'CANCELLED' => LessonStatus.cancelled,
    'ABSENT' => LessonStatus.absent,
    _ => LessonStatus.unknown,
  };
  return Lesson(
    id: textJson(j, 'id'),
    type: typeFromJson(j['lessonType']),
    start: instantJson(j, 'startTime'),
    end: instantJson(j, 'endTime'),
    status: status,
    studentId: textJson(j, 'studentId'),
    version: intJson(j, 'version'),
    instructorId: j['instructorId'] as String?,
    vehicleId: j['vehicleId'] as String?,
    actualStart: j['actualStartTime'] == null
        ? null
        : instantJson(j, 'actualStartTime'),
    actualEnd: j['actualEndTime'] == null
        ? null
        : instantJson(j, 'actualEndTime'),
  );
}

Slot slotFromJson(dynamic input) {
  final j = objectJson(input);
  return Slot(
    typeId: textJson(j, 'lessonTypeId'),
    instructorId: textJson(j, 'instructorId'),
    vehicleId: j['vehicleId'] as String?,
    start: instantJson(j, 'startTime'),
    end: instantJson(j, 'endTime'),
  );
}

Recommendation recommendationFromJson(dynamic input) {
  final j = objectJson(input);
  return Recommendation(
    slot: slotFromJson(j['slot']),
    score: intJson(j, 'score'),
    reasons: List<String>.from(j['reasons'] as List),
    ruleVersion: textJson(j, 'ruleVersion'),
    meetingPlaceId: j['meetingPlaceId'] as String?,
    distanceKm: (j['distanceKm'] as num?)?.toDouble(),
  );
}

ChangeRequest changeFromJson(dynamic input) {
  final j = objectJson(input);
  return ChangeRequest(
    id: textJson(j, 'id'),
    lessonId: textJson(j, 'lessonId'),
    action: textJson(j, 'action'),
    reason: textJson(j, 'reason'),
    explanation: textJson(j, 'explanation'),
    status: textJson(j, 'status'),
    lessonVersion: intJson(j, 'lessonVersion'),
    proposedStart: j['proposedStart'] == null
        ? null
        : instantJson(j, 'proposedStart'),
    instructorId: j['instructorId'] as String?,
    vehicleId: j['vehicleId'] as String?,
    decisionReason: j['decisionReason'] as String?,
  );
}
