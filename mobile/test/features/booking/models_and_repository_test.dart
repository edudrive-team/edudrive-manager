import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/features/booking/data/models/booking_json.dart';
import 'package:edudrive_mobile/features/booking/domain/entities/booking_models.dart';
import 'package:edudrive_mobile/features/booking/domain/entities/booking_drafts.dart';
import 'package:edudrive_mobile/features/booking/data/datasources/booking_remote.dart';
import 'package:edudrive_mobile/features/booking/data/repositories/http_booking_repository.dart';
import 'package:edudrive_mobile/features/booking/domain/usecases/reserve_lesson.dart';
import 'package:edudrive_mobile/core/network/logical_command.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';

import '../../support/planning_fixtures.dart';

void main() {
  test('Type de leçon réel : catégorie, UUID et durée', () {
    final value = typeFromJson(typeJson());
    expect(value.id, typeId);
    expect(value.category, 'B');
    expect(value.durationMinutes, 60);
  });
  for (final pair in {
    'REQUESTED': LessonStatus.requested,
    'SCHEDULED': LessonStatus.scheduled,
    'CONFIRMED': LessonStatus.confirmed,
    'IN_PROGRESS': LessonStatus.inProgress,
    'COMPLETED': LessonStatus.completed,
    'CANCELLED': LessonStatus.cancelled,
    'ABSENT': LessonStatus.absent,
    'FUTURE': LessonStatus.unknown,
  }.entries) {
    test(
      'Conversion du statut ${pair.key}',
      () => expect(
        lessonFromJson({...lessonJson(), 'status': pair.key}).status,
        pair.value,
      ),
    );
  }
  test('Les offsets JSON sont convertis en instants UTC', () {
    final lesson = lessonFromJson({
      ...lessonJson(),
      'startTime': '2030-01-04T11:00:00+01:00',
    });
    expect(lesson.start, DateTime.utc(2030, 1, 4, 10));
    expect(lesson.actualStart, isNull);
  });
  test(
    'Une date sans offset est refusée',
    () => expect(
      () =>
          lessonFromJson({...lessonJson(), 'startTime': '2030-01-04T10:00:00'}),
      throwsFormatException,
    ),
  );
  test('Une version JSON manquante est refusée', () {
    final value = lessonJson()..remove('version');
    expect(() => lessonFromJson(value), throwsFormatException);
  });
  test(
    'Une réponse non objet est refusée',
    () => expect(() => lessonFromJson([]), throwsFormatException),
  );
  test('Conversion d’une recommandation avec motifs explicites', () {
    final value = recommendationFromJson({
      'slot': slotJson(),
      'score': 30,
      'reasons': ['Continuité'],
      'ruleVersion': 'M2-1',
      'distanceKm': 2,
    });
    expect(value.slot.vehicleId, vehicleId);
    expect(value.reasons, ['Continuité']);
    expect(value.distanceKm, 2.0);
  });
  test('Les reçus de demande conservent les décisions du serveur', () {
    final value = changeFromJson({
      ...changeJson(),
      'decisionReason': 'Accepté par le secrétaire',
      'status': 'APPROVED',
    });
    expect(value.decisionReason, 'Accepté par le secrétaire');
    expect(value.status, 'APPROVED');
  });
  test('UUID v4 : une clé nouvelle par nouvelle intention', () {
    final keys = List.generate(100, (_) => newCommandId());
    expect(keys.toSet(), hasLength(100));
    expect(
      keys.every(
        (k) => RegExp(
          r'^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$',
        ).hasMatch(k),
      ),
      isTrue,
    );
  });
  test(
    'Le corps d’une commande est figé malgré une mutation du formulaire',
    () {
      final body = <String, dynamic>{'expectedVersion': 0};
      final command = LogicalCommand(path: '/test', body: body);
      body['expectedVersion'] = 7;
      expect(command.body['expectedVersion'], 0);
    },
  );
  test('Recherche de créneaux : noms exacts des paramètres Java', () async {
    final api = FakePlanningApi(),
        repo = HttpBookingRepository(BookingRemote(api));
    await repo.slots(
      const SlotQuery(
        date: '2030-01-04',
        typeId: typeId,
        studentId: studentId,
        instructorId: instructorId,
        vehicleId: vehicleId,
        durationMinutes: 60,
      ),
    );
    expect(api.requests.single.path, '/api/v1/slots');
    expect(api.requests.single.query, {
      'date': '2030-01-04',
      'lessonTypeId': typeId,
      'studentId': studentId,
      'instructorId': instructorId,
      'vehicleId': vehicleId,
      'durationMinutes': '60',
    });
  });
  test('Réservation incertaine : même clé, mêmes octets, un seul enregistrement simulé', () async {
    final api = FakePlanningApi()..commitThenTimeout = true,
        repo = HttpBookingRepository(BookingRemote(api));
    final flow = ReserveLesson(
      repo,
      BookingDraft(
        typeId: typeId,
        studentId: studentId,
        start: DateTime.utc(2030, 1, 4, 10),
        instructorId: instructorId,
        vehicleId: vehicleId,
      ),
      'stable-key',
    );
    await expectLater(flow.call(), throwsA(isA<ApiFailure>()));
    final lesson = await flow.call();
    expect(lesson.status, LessonStatus.confirmed);
    expect(api.createCount, 1);
    expect(api.requests[0].headers, api.requests[1].headers);
    expect(api.requests[0].encodedBody, api.requests[1].encodedBody);
  });
  test(
    'Annulation transmet expectedVersion et le motif sans recalcul de pénalité',
    () async {
      final api = FakePlanningApi(),
          repo = HttpBookingRepository(BookingRemote(api));
      await repo.edit(
        const LessonEdit(
          lessonId: lessonId,
          version: 0,
          action: 'cancellations',
          reason: 'PERSONAL',
        ),
        'cancel-key',
      );
      expect(
        api.requests.single.path,
        '/api/v1/lessons/$lessonId/cancellations',
      );
      expect(api.requests.single.body, {
        'expectedVersion': 0,
        'reason': 'PERSONAL',
      });
    },
  );
  test('Une affectation utilise PUT et les horaires ISO UTC', () async {
    final api = FakePlanningApi(),
        repo = HttpBookingRepository(BookingRemote(api));
    await repo.edit(
      LessonEdit(
        lessonId: lessonId,
        version: 0,
        action: 'assignments',
        start: DateTime.utc(2030, 1, 5, 10),
        instructorId: instructorId,
        vehicleId: vehicleId,
      ),
      'assign-key',
    );
    expect(api.requests.single.method, 'PUT');
    expect(api.requests.single.body!['expectedVersion'], 0);
    expect(api.requests.single.body!['startTime'], '2030-01-05T10:00:00.000Z');
  });
  test(
    'Arbitrage : action distincte de la mutation directe et clé conservée',
    () async {
      final api = FakePlanningApi(),
          repo = HttpBookingRepository(BookingRemote(api));
      await repo.requestChange(
        const LessonEdit(
          lessonId: lessonId,
          version: 0,
          action: 'CANCEL',
          explanation: 'Empêchement',
        ),
        'change-key',
      );
      expect(
        api.requests.single.path,
        '/api/v1/lessons/$lessonId/change-requests',
      );
      expect(api.requests.single.body!['action'], 'CANCEL');
    },
  );
  test(
    'Le calendrier personnel conserve le filtre de confidentialité',
    () async {
      final api = FakePlanningApi(),
          repo = HttpBookingRepository(BookingRemote(api));
      await repo.lessons(
        CalendarQuery(
          start: DateTime.utc(2030, 1, 1),
          end: DateTime.utc(2030, 1, 8),
          studentId: studentId,
        ),
      );
      expect(api.requests.single.query['studentId'], studentId);
      expect(api.requests.single.query.containsKey('instructorId'), isFalse);
    },
  );
  test(
    'L’offre flash envoie le consentement réel et une clé idempotente',
    () async {
      final api = FakePlanningApi(),
          repo = HttpBookingRepository(BookingRemote(api));
      await repo.claimFlash('offer', studentId, true, 'flash-key');
      expect(api.requests.single.headers['Idempotency-Key'], 'flash-key');
      expect(api.requests.single.body, {
        'studentId': studentId,
        'acceptShortNotice': true,
      });
    },
  );
}
