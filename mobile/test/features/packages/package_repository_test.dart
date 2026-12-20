import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/packages/data/datasources/package_remote_data_source.dart';
import 'package:edudrive_mobile/features/packages/data/repositories/package_repository_impl.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:edudrive_mobile/features/packages/domain/usecases/package_usecases.dart';
import 'package:flutter_test/flutter_test.dart';

import '../../support/fake_transport.dart';

Map<String, dynamic> packageJson({List<String> alerts = const ['LOW_BALANCE']}) => {
      'id': 'p-1',
      'studentId': 's-1',
      'offerId': 'o-1',
      'offerName': 'Formule 20 h',
      'licenseCategory': 'B',
      'status': 'ACTIVE',
      'startsOn': '2026-09-01',
      'expiresOn': '2027-03-01',
      'totalMinutes': 1200,
      'heldMinutes': 90,
      'consumedMinutes': 1020,
      'availableMinutes': 90,
      'totalMockExams': 2,
      'usedMockExams': 1,
      'alerts': alerts,
      'version': 3,
    };

void main() {
  late FakeTransport server;
  late PackageRepositoryImpl repository;

  setUp(() {
    server = FakeTransport((_) async => jsonResponse(200, packageJson()));
    repository = PackageRepositoryImpl(PackageRemoteDataSource(server));
  });

  test('mon forfait : solde, alertes et dates lus', () async {
    final p = (await GetMyPackage(repository)())!;
    expect(p.availableMinutes, 90);
    expect(p.alerts, {PackageAlert.lowBalance});
    expect(p.expiresOn, DateTime(2027, 3, 1));
    expect(p.remainingMockExams, 1);
    expect(p.usedRatio, closeTo(0.925, 1e-9));
  });

  test('pas de forfait : null au lieu d\'une erreur', () async {
    server.handler = (_) async => apiError(404, 'NO_PACKAGE');
    expect(await repository.myPackage(), isNull);
  });

  test('registre : types de mouvement, y compris MOCK_EXAM', () async {
    server.handler = (_) async => jsonResponse(200, [
          {'id': 'l1', 'type': 'CREDIT', 'minutesDelta': 1200, 'createdAt': '2026-09-01T08:00:00Z'},
          {'id': 'l2', 'type': 'MOCK_EXAM', 'minutesDelta': 0, 'reason': 'examen blanc', 'createdAt': '2026-10-01T08:00:00Z'},
        ]);
    final ledger = await GetMyLedger(repository)();
    expect(ledger.map((e) => e.type), [LedgerEntryType.credit, LedgerEntryType.mockExam]);
    expect(ledger.first.createdAt, DateTime.utc(2026, 9, 1, 8));
  });

  test('vue d\'ensemble filtrée par alerte', () async {
    server.handler = (_) async => jsonResponse(200, {
          'items': [
            {'studentId': 's-1', 'firstName': 'Youssef', 'lastName': 'Alaoui', 'pkg': packageJson()}
          ],
          'total': 1,
          'page': 0,
          'size': 20,
        });
    final page = await GetPackagesOverview(repository)(alert: PackageAlert.expiringSoon);
    expect(page.items.single.firstName, 'Youssef');
    expect(server.requests.single.query, {'page': '0', 'size': '20', 'alert': 'EXPIRING_SOON'});
  });

  test('ajustement : clé d\'idempotence envoyée en en-tête, motif obligatoire', () async {
    final p = (await repository.myPackage())!;
    final key = AdjustPackageMinutes.newIdempotencyKey();
    expect(key, matches(RegExp(r'^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$')));

    await AdjustPackageMinutes(repository)(p, minutes: 60, reason: ' geste commercial ', idempotencyKey: key);

    final r = server.requests.last;
    expect(r.path, '/api/v1/admin/students/s-1/packages/p-1/adjustments');
    expect(r.headers['Idempotency-Key'], key);
    expect(r.json, {'minutes': 60, 'reason': 'geste commercial'});
    expect(() => AdjustPackageMinutes(repository)(p, minutes: 60, reason: ' ', idempotencyKey: key),
        throwsA(isA<DomainFailure>()));
  });

  test('prolongation : date au format AAAA-MM-JJ, doit être postérieure', () async {
    final p = (await repository.myPackage())!;
    expect(() => ExtendPackage(repository)(p, newExpiresOn: DateTime(2027, 2, 1), reason: 'maladie'),
        throwsA(isA<DomainFailure>()));
    await ExtendPackage(repository)(p, newExpiresOn: DateTime(2027, 4, 15), reason: 'maladie');
    expect(server.requests.last.json, {'newExpiresOn': '2027-04-15', 'reason': 'maladie'});
  });

  test('attribution et offres', () async {
    await AssignPackage(repository)(studentId: 's-1', offerId: 'o-1', startsOn: DateTime(2027, 1, 5));
    expect(server.requests.last.json, {'offerId': 'o-1', 'startsOn': '2027-01-05'});

    server.handler = (_) async => jsonResponse(200, [
          {'id': 'o-1', 'name': 'Formule 20 h', 'licenseCategory': 'B', 'drivingMinutes': 1200, 'mockExams': 2, 'validityDays': 180, 'active': true}
        ]);
    final offers = await GetOffers(repository)(activeOnly: true);
    expect(offers.single.drivingMinutes, 1200);
    expect(server.requests.last.query, {'activeOnly': 'true'});
    expect(() => SaveOffer(repository)(const OfferDraft(name: 'x', licenseCategory: 'B', drivingMinutes: 10, mockExams: 0, validityDays: 30)),
        throwsA(isA<DomainFailure>()));
  });
}
