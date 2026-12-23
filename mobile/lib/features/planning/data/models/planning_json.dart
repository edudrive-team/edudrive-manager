import '../../../booking/data/models/booking_json.dart';
import '../../domain/entities/planning_models.dart';

InstructorPeriod periodFromJson(dynamic input) {
  final j = objectJson(input);
  return InstructorPeriod(
    id: textJson(j, 'id'),
    instructorId: textJson(j, 'instructorId'),
    start: instantJson(j, 'startTime'),
    end: instantJson(j, 'endTime'),
    kind: textJson(j, 'kind'),
    status: textJson(j, 'status'),
    reason: j['reason'] as String?,
  );
}

WaitEntry waitFromJson(dynamic input) {
  final j = objectJson(input);
  return WaitEntry(
    id: textJson(j, 'id'),
    studentId: textJson(j, 'studentId'),
    typeId: textJson(j, 'lessonTypeId'),
    from: instantJson(j, 'fromTime'),
    to: instantJson(j, 'toTime'),
    createdAt: instantJson(j, 'createdAt'),
    status: textJson(j, 'status'),
    instructorId: j['instructorId'] as String?,
    vehicleId: j['vehicleId'] as String?,
  );
}

FlashOffer flashFromJson(dynamic input) {
  final j = objectJson(input);
  return FlashOffer(
    id: textJson(j, 'id'),
    typeId: textJson(j, 'lessonTypeId'),
    instructorId: textJson(j, 'instructorId'),
    vehicleId: textJson(j, 'vehicleId'),
    start: instantJson(j, 'startTime'),
    end: instantJson(j, 'endTime'),
    expiresAt: instantJson(j, 'expiresAt'),
    status: textJson(j, 'status'),
    version: intJson(j, 'version'),
    invitationExpiresAt: j['invitationExpiresAt'] == null
        ? null
        : instantJson(j, 'invitationExpiresAt'),
  );
}

PracticalSession examFromJson(dynamic input) {
  final j = objectJson(input);
  return PracticalSession(
    id: textJson(j, 'id'),
    category: textJson(j, 'licenseCategory'),
    instructorId: textJson(j, 'instructorId'),
    vehicleId: textJson(j, 'vehicleId'),
    start: instantJson(j, 'startTime'),
    end: instantJson(j, 'endTime'),
    capacity: intJson(j, 'capacity'),
    location: textJson(j, 'location'),
    status: textJson(j, 'status'),
    version: intJson(j, 'version'),
  );
}

ExamRegistration registrationFromJson(dynamic input) {
  final j = objectJson(input);
  return ExamRegistration(
    id: textJson(j, 'id'),
    sessionId: textJson(j, 'sessionId'),
    studentId: textJson(j, 'studentId'),
    status: textJson(j, 'status'),
    createdAt: instantJson(j, 'createdAt'),
  );
}
