import '../../domain/repositories/booking_repository.dart';
import '../../domain/entities/booking_models.dart';
import '../../domain/entities/booking_drafts.dart';
import '../datasources/booking_remote.dart';
import '../models/booking_json.dart';
import '../../../../core/network/logical_command.dart';

Map<String, String> calendarParameters(CalendarQuery q) => {
  'start': q.start.toUtc().toIso8601String(),
  'end': q.end.toUtc().toIso8601String(),
  if (q.studentId != null) 'studentId': q.studentId!,
  if (q.instructorId != null) 'instructorId': q.instructorId!,
  if (q.vehicleId != null) 'vehicleId': q.vehicleId!,
};
Map<String, dynamic> recommendationBody(RecommendationQuery q) => {
  'studentId': q.studentId,
  'lessonTypeId': q.typeId,
  'fromDate': q.fromDate,
  'days': q.days,
  'instructorIds': q.instructors,
  'vehicleIds': q.vehicles,
  'limit': q.limit,
  if (q.preferredInstructorId != null)
    'preferredInstructorId': q.preferredInstructorId,
  if (q.preferredTime != null) 'preferredTime': q.preferredTime,
};

class HttpBookingRepository implements BookingRepository {
  HttpBookingRepository(this.remote);
  final BookingRemote remote;
  @override
  Future<List<LessonType>> types() =>
      remote.list('/api/v1/lesson-types', typeFromJson);
  @override
  Future<LessonType> saveType({
    String? id,
    required String name,
    required String category,
    required int duration,
  }) async => typeFromJson(
    await remote.api.request(
      id == null ? 'POST' : 'PUT',
      '/api/v1/lesson-types${id == null ? '' : '/$id'}',
      body: {
        'name': name,
        'licenseCategory': category,
        'durationMinutes': duration,
      },
    ),
  );
  @override
  Future<List<Slot>> slots(SlotQuery q) => remote.list(
    '/api/v1/slots',
    slotFromJson,
    query: {
      'date': q.date,
      'lessonTypeId': q.typeId,
      'studentId': q.studentId,
      if (q.instructorId != null) 'instructorId': q.instructorId!,
      if (q.vehicleId != null) 'vehicleId': q.vehicleId!,
      if (q.durationMinutes != null) 'durationMinutes': '${q.durationMinutes}',
    },
  );
  @override
  Future<List<Recommendation>> recommendations(
    RecommendationQuery q, {
    String? lessonId,
  }) async {
    final result = await remote.api.request(
      'POST',
      lessonId == null
          ? '/api/v1/planning/recommendations'
          : '/api/v1/planning/lessons/$lessonId/reassignment-proposals',
      body: recommendationBody(q),
    );
    return (result as List).map(recommendationFromJson).toList();
  }

  @override
  Future<List<Lesson>> lessons(CalendarQuery q) => remote.list(
    '/api/v1/bookings',
    lessonFromJson,
    query: calendarParameters(q),
  );
  @override
  Future<Lesson> lesson(String id) async =>
      lessonFromJson(await remote.api.request('GET', '/api/v1/lessons/$id'));
  @override
  Future<Lesson> create(BookingDraft d, String commandKey) => remote.command(
    LogicalCommand(
      path: '/api/v1/bookings',
      key: commandKey,
      body: {
        'lessonTypeId': d.typeId,
        'studentId': d.studentId,
        'startTime': d.start.toUtc().toIso8601String(),
        'instructorId': d.instructorId,
        'vehicleId': d.vehicleId,
        'confirm': d.confirm,
        'allowOverdraft': d.allowOverdraft,
      },
    ),
    lessonFromJson,
  );
  Map<String, dynamic> _editBody(LessonEdit e) => {
    'expectedVersion': e.version,
    if (['schedule', 'reschedules', 'assignments'].contains(e.action)) ...{
      'startTime': e.start!.toUtc().toIso8601String(),
      'instructorId': e.instructorId,
      'vehicleId': e.vehicleId,
    },
    if (e.action == 'cancellations') 'reason': e.reason,
    if (e.action == 'absences') 'justified': e.justified,
    if (e.action == 'confirmations') 'allowOverdraft': e.allowOverdraft,
  };
  @override
  Future<Lesson> edit(LessonEdit e, String commandKey) => remote.command(
    LogicalCommand(
      method: e.action == 'assignments' ? 'PUT' : 'POST',
      path: '/api/v1/lessons/${e.lessonId}/${e.action}',
      key: commandKey,
      body: _editBody(e),
    ),
    lessonFromJson,
  );
  @override
  Future<ChangeRequest> requestChange(LessonEdit e, String commandKey) =>
      remote.command(
        LogicalCommand(
          path: '/api/v1/lessons/${e.lessonId}/change-requests',
          key: commandKey,
          body: {
            'expectedVersion': e.version,
            'action': e.action,
            'reason': e.reason,
            'explanation': e.explanation,
            if (e.start != null)
              'proposedStart': e.start!.toUtc().toIso8601String(),
            if (e.instructorId != null) 'instructorId': e.instructorId,
            if (e.vehicleId != null) 'vehicleId': e.vehicleId,
          },
        ),
        changeFromJson,
      );
  @override
  Future<List<ChangeRequest>> pendingChanges() =>
      remote.list('/api/v1/change-requests', changeFromJson);
  @override
  Future<ChangeRequest> decide(
    String id,
    bool accepted,
    String reason,
    String commandKey,
  ) => remote.command(
    LogicalCommand(
      path: '/api/v1/change-requests/$id/decisions',
      key: commandKey,
      body: {'accepted': accepted, 'reason': reason},
    ),
    changeFromJson,
  );
  @override
  Future<Lesson> claimFlash(
    String id,
    String studentId,
    bool consent,
    String commandKey,
  ) => remote.command(
    LogicalCommand(
      path: '/api/v1/planning/flash-slots/$id/claims',
      key: commandKey,
      body: {'studentId': studentId, 'acceptShortNotice': consent},
    ),
    lessonFromJson,
  );
}
