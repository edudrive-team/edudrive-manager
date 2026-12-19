import 'dart:typed_data';

import '../../domain/repositories/planning_repository.dart';
import '../../domain/entities/planning_models.dart';
import '../../domain/entities/planning_drafts.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/data/repositories/http_booking_repository.dart';
import '../datasources/planning_remote.dart';
import '../models/planning_json.dart';
import '../../../../core/network/logical_command.dart';

class HttpPlanningRepository implements PlanningRepository {
  HttpPlanningRepository(this.remote);
  final PlanningRemote remote;
  static const prefix = '/api/v1/planning';
  @override
  Future<List<InstructorPeriod>> periods(CalendarQuery q) => remote.list(
    '/api/v1/instructor-periods',
    periodFromJson,
    query: {
      'start': q.start.toUtc().toIso8601String(),
      'end': q.end.toUtc().toIso8601String(),
      if (q.instructorId != null) 'instructorId': q.instructorId!,
    },
  );
  @override
  Future<InstructorPeriod> savePeriod(PeriodDraft d, {String? id}) async {
    final endpoint = switch (d.kind) {
      'AVAILABLE' => 'availabilities',
      'UNAVAILABLE' => 'unavailabilities',
      _ => 'leave-requests',
    };
    return periodFromJson(
      await remote.api.request(
        id == null ? 'POST' : 'PUT',
        id == null ? '/api/v1/$endpoint' : '/api/v1/instructor-periods/$id',
        body: {
          if (id == null) 'instructorId': d.instructorId,
          'startTime': d.start.toUtc().toIso8601String(),
          'endTime': d.end.toUtc().toIso8601String(),
          if (d.reason != null) 'reason': d.reason,
        },
      ),
    );
  }

  @override
  Future<InstructorPeriod> cancelPeriod(String id) async => periodFromJson(
    await remote.api.request('DELETE', '/api/v1/instructor-periods/$id'),
  );
  @override
  Future<InstructorPeriod> decideLeave(String id, bool accepted) async =>
      periodFromJson(
        await remote.api.request(
          'POST',
          '/api/v1/leave-requests/$id/decisions',
          body: {'accepted': accepted},
        ),
      );
  @override
  Future<List<WaitEntry>> waitlist(String? studentId) => remote.list(
    '$prefix/waitlist',
    waitFromJson,
    query: {'studentId': ?studentId},
  );
  @override
  Future<WaitEntry> join(WaitDraft d, String commandKey) => remote.command(
    LogicalCommand(
      path: '$prefix/waitlist',
      key: commandKey,
      body: {
        'studentId': d.studentId,
        'lessonTypeId': d.typeId,
        'fromTime': d.from.toUtc().toIso8601String(),
        'toTime': d.to.toUtc().toIso8601String(),
        if (d.instructorId != null) 'instructorId': d.instructorId,
        if (d.vehicleId != null) 'vehicleId': d.vehicleId,
      },
    ),
    waitFromJson,
  );
  @override
  Future<WaitEntry> cancelWait(String id, String commandKey) => remote.command(
    LogicalCommand(
      path: '$prefix/waitlist/$id/cancellations',
      key: commandKey,
      body: {},
    ),
    waitFromJson,
  );
  @override
  Future<List<FlashOffer>> offers(String studentId) => remote.list(
    '$prefix/flash-slots',
    flashFromJson,
    query: {'studentId': studentId},
  );
  @override
  Future<FlashOffer> publishFlash(
    String typeId,
    String instructorId,
    String vehicleId,
    DateTime start,
    String commandKey,
  ) => remote.command(
    LogicalCommand(
      path: '$prefix/flash-slots',
      key: commandKey,
      body: {
        'lessonTypeId': typeId,
        'instructorId': instructorId,
        'vehicleId': vehicleId,
        'startTime': start.toUtc().toIso8601String(),
      },
    ),
    flashFromJson,
  );
  @override
  Future<FlashOffer> cancelFlash(String id, String commandKey) =>
      remote.command(
        LogicalCommand(
          path: '$prefix/flash-slots/$id/cancellations',
          key: commandKey,
          body: {},
        ),
        flashFromJson,
      );
  @override
  Future<List<PracticalSession>> exams(CalendarQuery q) => remote.list(
    '$prefix/practical-sessions',
    examFromJson,
    query: calendarParameters(q)..remove('vehicleId'),
  );
  Map<String, dynamic> _examBody(ExamDraft d) => {
    'licenseCategory': d.category,
    'instructorId': d.instructorId,
    'vehicleId': d.vehicleId,
    'startTime': d.start.toUtc().toIso8601String(),
    'endTime': d.end.toUtc().toIso8601String(),
    'capacity': d.capacity,
    'location': d.location,
  };
  @override
  Future<PracticalSession> saveExam(
    ExamDraft d,
    String commandKey, {
    String? id,
    int? version,
  }) => remote.command(
    LogicalCommand(
      path: id == null
          ? '$prefix/practical-sessions'
          : '$prefix/practical-sessions/$id',
      method: id == null ? 'POST' : 'PUT',
      key: commandKey,
      body: id == null
          ? _examBody(d)
          : {'version': version, 'session': _examBody(d)},
    ),
    examFromJson,
  );
  @override
  Future<PracticalSession> cancelExam(
    String id,
    int version,
    String commandKey,
  ) => remote.command(
    LogicalCommand(
      path: '$prefix/practical-sessions/$id/cancellations',
      key: commandKey,
      body: {'version': version},
    ),
    examFromJson,
  );
  @override
  Future<List<ExamRegistration>> registrations(
    String id, {
    String? studentId,
  }) => remote.list(
    '$prefix/practical-sessions/$id/registrations',
    registrationFromJson,
    query: {'studentId': ?studentId},
  );
  @override
  Future<ExamRegistration> register(
    String id,
    String studentId,
    String commandKey,
  ) => remote.command(
    LogicalCommand(
      path: '$prefix/practical-sessions/$id/registrations',
      key: commandKey,
      body: {'studentId': studentId},
    ),
    registrationFromJson,
  );
  @override
  Future<ExamRegistration> cancelRegistration(String id, String commandKey) =>
      remote.command(
        LogicalCommand(
          path: '$prefix/practical-registrations/$id/cancellations',
          key: commandKey,
          body: {},
        ),
        registrationFromJson,
      );
  @override
  Future<Uint8List> exportIcs(CalendarQuery q) => remote.api.download(
    '$prefix/calendar.ics',
    query: calendarParameters(q)..remove('vehicleId'),
  );
}
