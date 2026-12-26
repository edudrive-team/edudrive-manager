import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/features/planning/data/models/planning_json.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_remote.dart';
import 'package:edudrive_mobile/features/planning/data/repositories/http_planning_repository.dart';
import 'package:edudrive_mobile/features/planning/domain/entities/planning_drafts.dart';
import 'package:edudrive_mobile/features/planning/domain/usecases/replace_wait_entry.dart';
import 'package:edudrive_mobile/features/booking/domain/entities/booking_drafts.dart';

import '../../support/planning_fixtures.dart';

void main() {
  test('Disponibilité : nature et statut restent distincts', () {
    final p = periodFromJson({
      ...periodJson(),
      'kind': 'LEAVE',
      'status': 'PENDING',
    });
    expect(p.kind, 'LEAVE');
    expect(p.status, 'PENDING');
  });
  test('Attente : dates et préférences facultatives sont conservées', () {
    final w = waitFromJson({...waitJson(), 'instructorId': null});
    expect(w.instructorId, isNull);
    expect(w.status, 'ACTIVE');
  });
  test('Une invitation utilise sa propre échéance lorsqu’elle est fournie', () {
    final f = flashFromJson({
      ...flashJson(),
      'invitationExpiresAt': '2030-01-01T00:05:00Z',
    });
    expect(f.deadline, DateTime.utc(2030, 1, 1, 0, 5));
  });
  test('Sans échéance individuelle, la limite globale est explicite', () {
    final f = flashFromJson(flashJson()..remove('invitationExpiresAt'));
    expect(f.invitationExpiresAt, isNull);
    expect(f.deadline, f.expiresAt);
  });
  test('Session pratique : capacité, lieu et version sont lus du serveur', () {
    final e = examFromJson(examJson());
    expect(e.capacity, 5);
    expect(e.location, 'Centre Casablanca');
    expect(e.version, 0);
  });
  test('Création d’attente : chemin, corps et clé Java exacts', () async {
    final api = FakePlanningApi(),
        repo = HttpPlanningRepository(PlanningRemote(api));
    await repo.join(
      WaitDraft(
        studentId: studentId,
        typeId: typeId,
        from: DateTime.utc(2030, 1, 2),
        to: DateTime.utc(2030, 1, 3),
      ),
      'join-key',
    );
    expect(api.requests.single.path, '/api/v1/planning/waitlist');
    expect(api.requests.single.body!['lessonTypeId'], typeId);
    expect(api.requests.single.headers['Idempotency-Key'], 'join-key');
  });
  test(
    'Modifier des préférences est un remplacement explicite en deux commandes',
    () async {
      final api = FakePlanningApi(),
          repo = HttpPlanningRepository(PlanningRemote(api));
      final useCase = ReplaceWaitEntry(
        repo,
        waitJson()['id'] as String,
        WaitDraft(
          studentId: studentId,
          typeId: typeId,
          from: DateTime.utc(2030, 1, 2),
          to: DateTime.utc(2030, 1, 3),
        ),
        'cancel-key',
        'rejoin-key',
      );
      await useCase.call();
      expect(api.requests.map((r) => r.headers['Idempotency-Key']), [
        'cancel-key',
        'rejoin-key',
      ]);
      await useCase.call();
      expect(
        api.requests.where((r) => r.path.endsWith('/cancellations')),
        hasLength(1),
      );
      expect(api.requests.last.headers['Idempotency-Key'], 'rejoin-key');
    },
  );
  test(
    'Les périodes n’envoient pas une fausse clé de commande non supportée',
    () async {
      final api = FakePlanningApi(),
          repo = HttpPlanningRepository(PlanningRemote(api));
      await repo.savePeriod(
        PeriodDraft(
          instructorId: instructorId,
          start: DateTime.utc(2030, 1, 4, 8),
          end: DateTime.utc(2030, 1, 4, 18),
          kind: 'AVAILABLE',
        ),
      );
      expect(api.requests.single.path, '/api/v1/availabilities');
      expect(api.requests.single.headers, isEmpty);
    },
  );
  test('Le congé utilise son endpoint et sa décision réelle', () async {
    final api = FakePlanningApi(),
        repo = HttpPlanningRepository(PlanningRemote(api));
    await repo.decideLeave('period', false);
    expect(api.requests.single.path, '/api/v1/leave-requests/period/decisions');
    expect(api.requests.single.body, {'accepted': false});
  });
  test(
    'Modification de session : version imbriquée différente de expectedVersion',
    () async {
      final api = FakePlanningApi(),
          repo = HttpPlanningRepository(PlanningRemote(api));
      await repo.saveExam(
        ExamDraft(
          category: 'B',
          instructorId: instructorId,
          vehicleId: vehicleId,
          start: DateTime.utc(2030, 1, 8, 10),
          end: DateTime.utc(2030, 1, 8, 12),
          capacity: 5,
          location: 'Centre',
        ),
        'exam-key',
        id: examId,
        version: 0,
      );
      expect(api.requests.single.method, 'PUT');
      expect(api.requests.single.body!['version'], 0);
      expect(api.requests.single.body!['session'], isA<Map>());
      expect(api.requests.single.body!.containsKey('expectedVersion'), isFalse);
    },
  );
  test('Les inscriptions d’un élève restent filtrées par studentId', () async {
    final api = FakePlanningApi(),
        repo = HttpPlanningRepository(PlanningRemote(api));
    await repo.registrations(examId, studentId: studentId);
    expect(api.requests.single.query, {'studentId': studentId});
  });
  test('Export ICS : octets natifs sans décodage JSON', () async {
    final api = FakePlanningApi(),
        repo = HttpPlanningRepository(PlanningRemote(api));
    final bytes = await repo.exportIcs(
      CalendarQuery(
        start: DateTime.utc(2030, 1, 1),
        end: DateTime.utc(2030, 1, 8),
        studentId: studentId,
      ),
    );
    expect(String.fromCharCodes(bytes), contains('BEGIN:VCALENDAR'));
    expect(api.requests.single.path, '/api/v1/planning/calendar.ics');
    expect(api.requests.single.query['studentId'], studentId);
  });
}
