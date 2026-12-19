import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:material_ui/material_ui.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';
import 'package:edudrive_mobile/core/config/resource_directory.dart';
import 'package:edudrive_mobile/core/config/m2_dependencies.dart';
import 'package:edudrive_mobile/core/config/school_time.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/core/network/api_transport.dart';
import 'package:edudrive_mobile/core/network/logical_command.dart';
import 'package:edudrive_mobile/features/booking/data/datasources/booking_remote.dart';
import 'package:edudrive_mobile/features/booking/data/repositories/http_booking_repository.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_remote.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_socket.dart';
import 'package:edudrive_mobile/features/planning/data/repositories/http_planning_repository.dart';
import 'package:edudrive_mobile/features/planning/domain/repositories/calendar_file.dart';
import 'package:edudrive_mobile/planning_app.dart';

// Ces identités et réponses existent exclusivement dans test/ et integration_test/.
const studentId = '11111111-1111-4111-8111-111111111111';
const instructorId = '22222222-2222-4222-8222-222222222222';
const vehicleId = '33333333-3333-4333-8333-333333333333';
const typeId = '44444444-4444-4444-8444-444444444444';
const lessonId = '55555555-5555-4555-8555-555555555555';
const examId = '66666666-6666-4666-8666-666666666666';
Map<String, dynamic> typeJson() => {
  'id': typeId,
  'name': 'Conduite en ville',
  'licenseCategory': 'B',
  'durationMinutes': 60,
};
Map<String, dynamic> lessonJson() => {
  'id': lessonId,
  'lessonType': typeJson(),
  'startTime': '2030-01-04T10:00:00Z',
  'endTime': '2030-01-04T11:00:00Z',
  'status': 'CONFIRMED',
  'studentId': studentId,
  'instructorId': instructorId,
  'vehicleId': vehicleId,
  'actualStartTime': null,
  'actualEndTime': null,
  'version': 0,
};
Map<String, dynamic> slotJson([String date = '2030-01-04']) => {
  'lessonTypeId': typeId,
  'instructorId': instructorId,
  'vehicleId': vehicleId,
  'startTime': '${date}T10:00:00Z',
  'endTime': '${date}T11:00:00Z',
};
Map<String, dynamic> examJson() => {
  'id': examId,
  'licenseCategory': 'B',
  'instructorId': instructorId,
  'vehicleId': vehicleId,
  'startTime': '2030-01-08T10:00:00Z',
  'endTime': '2030-01-08T12:00:00Z',
  'capacity': 5,
  'location': 'Centre Casablanca',
  'status': 'SCHEDULED',
  'version': 0,
};
Map<String, dynamic> flashJson({DateTime? deadline}) => {
  'id': '77777777-7777-4777-8777-777777777777',
  'lessonTypeId': typeId,
  'instructorId': instructorId,
  'vehicleId': vehicleId,
  'startTime': '2030-01-02T10:00:00Z',
  'endTime': '2030-01-02T11:00:00Z',
  'expiresAt': (deadline ?? DateTime.utc(2030, 1, 1, 0, 10)).toIso8601String(),
  'invitationExpiresAt': (deadline ?? DateTime.utc(2030, 1, 1, 0, 10))
      .toIso8601String(),
  'createdAt': '2030-01-01T00:00:00Z',
  'status': 'OPEN',
  'version': 0,
};
Map<String, dynamic> waitJson() => {
  'id': '88888888-8888-4888-8888-888888888888',
  'studentId': studentId,
  'lessonTypeId': typeId,
  'instructorId': instructorId,
  'vehicleId': vehicleId,
  'fromTime': '2030-01-02T09:00:00Z',
  'toTime': '2030-01-02T12:00:00Z',
  'createdAt': '2030-01-01T00:00:00Z',
  'status': 'ACTIVE',
};
Map<String, dynamic> periodJson() => {
  'id': '99999999-9999-4999-8999-999999999999',
  'instructorId': instructorId,
  'startTime': '2030-01-04T08:00:00Z',
  'endTime': '2030-01-04T18:00:00Z',
  'kind': 'AVAILABLE',
  'status': 'APPROVED',
  'reason': null,
};
Map<String, dynamic> changeJson() => {
  'id': 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
  'lessonId': lessonId,
  'action': 'CANCEL',
  'requestedBy': studentId,
  'reason': 'PERSONAL',
  'explanation': 'Demande de test',
  'lessonVersion': 0,
  'status': 'PENDING',
  'proposedStart': null,
  'instructorId': null,
  'vehicleId': null,
  'decisionReason': null,
};

class TestRequest {
  TestRequest(
    this.method,
    this.path,
    this.query,
    this.headers,
    this.body,
    this.encodedBody,
  );
  final String method, path;
  final Map<String, String> query, headers;
  final Map<String, dynamic>? body;
  final String? encodedBody;
}

class FakePlanningApi implements ApiTransport {
  @override
  DateTime serverNow = DateTime.utc(2030, 1, 1);
  final List<TestRequest> requests = [];
  final List<Map<String, dynamic>> lessonItems = [lessonJson()],
      waitItems = [waitJson()],
      examItems = [examJson()],
      flashItems = [flashJson()],
      periodItems = [periodJson()],
      changeItems = [];
  final Map<String, dynamic> receipts = {};
  final Map<String, ApiFailure> failures = {};
  bool commitThenTimeout = false;
  int createCount = 0;
  dynamic clone(dynamic value) => jsonDecode(jsonEncode(value));
  @override
  Future<dynamic> request(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, String>? headers,
    Map<String, dynamic>? body,
    String? encodedBody,
  }) async {
    final input = encodedBody == null
        ? body
        : jsonDecode(encodedBody) as Map<String, dynamic>;
    requests.add(
      TestRequest(
        method,
        path,
        Map.of(query ?? {}),
        Map.of(headers ?? {}),
        input,
        encodedBody,
      ),
    );
    if (failures.containsKey(path)) throw failures[path]!;
    if (method == 'GET') {
      if (path == '/api/v1/lesson-types') return [typeJson()];
      if (path == '/api/v1/slots') {
        return [slotJson(query?['date'] ?? '2030-01-04')];
      }
      if (path == '/api/v1/bookings') return clone(lessonItems);
      if (path.startsWith('/api/v1/lessons/')) {
        return clone(
          lessonItems.firstWhere((l) => l['id'] == path.split('/').last),
        );
      }
      if (path == '/api/v1/change-requests') return clone(changeItems);
      if (path == '/api/v1/instructor-periods') return clone(periodItems);
      if (path.endsWith('/waitlist')) return clone(waitItems);
      if (path.endsWith('/flash-slots')) return clone(flashItems);
      if (path.endsWith('/practical-sessions')) return clone(examItems);
      if (path.endsWith('/registrations')) {
        return [
          {
            'id': 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
            'sessionId': examId,
            'studentId': studentId,
            'status': 'ACTIVE',
            'createdAt': '2030-01-01T00:00:00Z',
          },
        ];
      }
      throw StateError('GET non prévu : $path');
    }
    if (path.endsWith('/recommendations') ||
        path.endsWith('/reassignment-proposals')) {
      return [
        {
          'slot': slotJson(input?['fromDate'] as String? ?? '2030-01-04'),
          'score': 40,
          'reasons': ['Moniteur préféré (+40)'],
          'ruleVersion': 'M2-1',
          'meetingPlaceId': null,
          'distanceKm': null,
        },
      ];
    }
    final key = headers?['Idempotency-Key'];
    if (key != null && receipts.containsKey(key)) return clone(receipts[key]);
    dynamic result;
    if (path == '/api/v1/bookings') {
      createCount++;
      result = {
        ...lessonJson(),
        'id': newCommandId(),
        'startTime': input!['startTime'],
        'endTime': DateTime.parse(input['startTime'] as String)
            .add(const Duration(hours: 1))
            .toUtc()
            .toIso8601String(),
      };
      lessonItems.add(result as Map<String, dynamic>);
    } else if (path.endsWith('/claims')) {
      result = lessonJson();
      flashItems.clear();
    } else if (path.endsWith('/change-requests')) {
      result = {...changeJson(), 'id': newCommandId(), ...input!};
      changeItems.add(result as Map<String, dynamic>);
    } else if (path.startsWith('/api/v1/change-requests/')) {
      result = {
        ...changeJson(),
        'status': input!['accepted'] == true ? 'APPROVED' : 'REJECTED',
        'decisionReason': input['reason'],
      };
    } else if (path.startsWith('/api/v1/lessons/')) {
      final current = lessonItems.firstWhere(
        (l) => l['id'] == path.split('/')[4],
      );
      current['version'] = (current['version'] as int) + 1;
      if (path.endsWith('/cancellations')) {
        current['status'] = 'CANCELLED';
      } else if (path.endsWith('/absences')) {
        current['status'] = 'ABSENT';
      } else if (path.endsWith('/confirmations')) {
        current['status'] = 'CONFIRMED';
      } else if (input?['startTime'] != null) {
        current['startTime'] = input!['startTime'];
        current['endTime'] = DateTime.parse(input['startTime'] as String)
            .add(const Duration(hours: 1))
            .toUtc()
            .toIso8601String();
      }
      result = current;
    } else if (path == '/api/v1/lesson-types' ||
        path.startsWith('/api/v1/lesson-types/')) {
      result = {...typeJson(), ...input!};
    } else if (path == '/api/v1/availabilities' ||
        path == '/api/v1/unavailabilities' ||
        path == '/api/v1/leave-requests') {
      result = {
        ...periodJson(),
        'id': newCommandId(),
        ...input!,
        'kind': path.endsWith('unavailabilities')
            ? 'UNAVAILABLE'
            : path.endsWith('leave-requests')
            ? 'LEAVE'
            : 'AVAILABLE',
        'status': path.endsWith('leave-requests') ? 'PENDING' : 'APPROVED',
      };
      periodItems.add(result as Map<String, dynamic>);
    } else if (path.startsWith('/api/v1/instructor-periods/')) {
      result = {
        ...periodJson(),
        ...?input,
        'status': method == 'DELETE' ? 'CANCELLED' : 'APPROVED',
      };
    } else if (path.startsWith('/api/v1/leave-requests/')) {
      result = {
        ...periodJson(),
        'kind': 'LEAVE',
        'status': input!['accepted'] == true ? 'APPROVED' : 'REJECTED',
      };
    } else if (path.endsWith('/waitlist')) {
      result = {...waitJson(), ...input!, 'id': newCommandId()};
      waitItems.add(result as Map<String, dynamic>);
    } else if (path.contains('/waitlist/') && path.endsWith('/cancellations')) {
      result = {
        ...waitItems.firstWhere((w) => w['id'] == path.split('/')[5]),
        'status': 'CANCELLED',
      };
      waitItems.removeWhere((w) => w['id'] == path.split('/')[5]);
      waitItems.add(result as Map<String, dynamic>);
    } else if (path.endsWith('/flash-slots')) {
      result = {...flashJson(), ...input!};
    } else if (path.contains('/flash-slots/') &&
        path.endsWith('/cancellations')) {
      result = {...flashJson(), 'status': 'CANCELLED'};
    } else if (path.endsWith('/practical-sessions')) {
      result = {...examJson(), ...input!, 'id': newCommandId()};
      examItems.add(result as Map<String, dynamic>);
    } else if (path.contains('/practical-sessions/') && method == 'PUT') {
      result = {
        ...examJson(),
        ...Map<String, dynamic>.from(input!['session'] as Map),
        'version': 1,
      };
    } else if (path.contains('/practical-sessions/') &&
        path.endsWith('/cancellations')) {
      result = {...examJson(), 'status': 'CANCELLED', 'version': 1};
    } else if (path.endsWith('/registrations') ||
        path.contains('/practical-registrations/')) {
      result = {
        'id': newCommandId(),
        'sessionId': examId,
        'studentId': input?['studentId'] ?? studentId,
        'status': path.endsWith('cancellations') ? 'CANCELLED' : 'ACTIVE',
        'createdAt': '2030-01-01T00:00:00Z',
      };
    } else {
      throw StateError('Mutation non prévue : $method $path');
    }
    if (key != null) receipts[key] = clone(result);
    if (commitThenTimeout && path == '/api/v1/bookings') {
      commitThenTimeout = false;
      throw const ApiFailure(0, 'NETWORK_TIMEOUT');
    }
    return clone(result);
  }

  @override
  Future<Uint8List> download(String path, {Map<String, String>? query}) async {
    requests.add(TestRequest('GET', path, Map.of(query ?? {}), {}, null, null));
    return Uint8List.fromList(
      utf8.encode('BEGIN:VCALENDAR\r\nVERSION:2.0\r\nEND:VCALENDAR\r\n'),
    );
  }
}

class FakeDirectory implements ResourceDirectory {
  @override
  Future<List<ResourceOption>> students() async => [
    const ResourceOption(studentId, 'Salma'),
  ];
  @override
  Future<List<ResourceOption>> instructors() async => [
    const ResourceOption(instructorId, 'Nadia El Amrani', subtitle: 'Permis B'),
  ];
  @override
  Future<List<ResourceOption>> vehicles() async => [
    const ResourceOption(vehicleId, 'Clio · École', subtitle: 'Permis B'),
  ];
  @override
  Future<PackageSummary?> packageFor(String studentId) async =>
      const PackageSummary(availableMinutes: 600);
}

class FakeCalendarFiles implements CalendarFiles {
  Uint8List? saved;
  int shared = 0, opened = 0;
  bool canOpen = false;
  @override
  Future<String> save(Uint8List bytes) async {
    saved = bytes;
    return 'private-test.ics';
  }

  @override
  Future<void> share(String handle) async {
    shared++;
  }

  @override
  Future<bool> open(String handle) async {
    opened++;
    return canOpen;
  }
}

class FakeConnection implements PlanningConnection {
  final controller = StreamController<dynamic>.broadcast();
  @override
  int? closeCode;
  @override
  Stream<dynamic> get messages => controller.stream;
  @override
  Future<void> close() async {
    if (!controller.isClosed) await controller.close();
  }
}

const studentPermissions = {
  'VIEW_TYPES',
  'REQUEST_LESSON',
  'VIEW_LESSON',
  'CONFIRM_LESSON',
  'CANCEL_LESSON',
  'RESCHEDULE_LESSON',
  'VIEW_CALENDAR',
};
const instructorPermissions = {
  'VIEW_TYPES',
  'VIEW_LESSON',
  'VIEW_CALENDAR',
  'MANAGE_AVAILABILITY',
  'REQUEST_LEAVE',
  'RUN_LESSON',
  'DECLARE_ABSENCE',
};
const staffPermissions = {
  ...studentPermissions,
  'MANAGE_TYPES',
  'SCHEDULE_LESSON',
  'ARBITRATE',
  'OVERRIDE_BALANCE',
  'APPROVE_LEAVE',
  'VIEW_GLOBAL_CALENDAR',
  'MANAGE_AVAILABILITY',
  'REQUEST_LEAVE',
  'DECLARE_ABSENCE',
};

class PlanningFixture {
  PlanningFixture({String role = 'student', this.locale = const Locale('fr')}) {
    final permissions = role == 'staff'
        ? staffPermissions
        : role == 'instructor'
        ? instructorPermissions
        : studentPermissions;
    bridge.connect(
      MemberSession(
        actorId: role == 'student'
            ? studentId
            : role == 'instructor'
            ? instructorId
            : 'cccccccc-cccc-4ccc-8ccc-cccccccccccc',
        displayName: role == 'student'
            ? 'Salma'
            : role == 'instructor'
            ? 'Nadia'
            : 'Secrétariat',
        studentId: role == 'student' ? studentId : null,
        instructorId: role == 'instructor' ? instructorId : null,
        permissions: permissions,
      ),
      () async => {'Authorization': 'Bearer test-only'},
    );
  }
  final Locale locale;
  final bridge = SessionBridge(),
      api = FakePlanningApi(),
      files = FakeCalendarFiles(),
      directory = FakeDirectory();
  M2Dependencies? dependencies;
  Widget app() => EduDrivePlanningApp(
    sessions: bridge,
    initialLocale: locale,
    compose: (session) {
      return dependencies = M2Dependencies(
        booking: HttpBookingRepository(BookingRemote(api)),
        planning: HttpPlanningRepository(PlanningRemote(api)),
        directory: directory,
        session: session,
        time: SchoolTime(),
        api: api,
        files: files,
        testLabel: true,
        realtime: PlanningRealtime(
          uri: Uri.parse('ws://test.invalid/ws/planning'),
          headers: bridge.headers,
          connector: (uri, headers) async => FakeConnection(),
        ),
      );
    },
  );
}
