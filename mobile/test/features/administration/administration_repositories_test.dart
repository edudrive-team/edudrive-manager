import 'dart:typed_data';

import 'package:edudrive_mobile/features/administration/data/datasources/administration_remote_data_sources.dart';
import 'package:edudrive_mobile/features/administration/data/repositories/administration_repositories_impl.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/audit.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/privacy.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/school.dart';
import 'package:edudrive_mobile/features/administration/domain/usecases/administration_usecases.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/contacts.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';

import '../../support/fake_transport.dart';

Map<String, dynamic> page(List<Map<String, dynamic>> items) => {'items': items, 'total': items.length, 'page': 0, 'size': 20};

final studentJson = {
  'id': 's-1',
  'firstName': 'Salma',
  'lastName': 'Berrada',
  'email': 'salma@edudrive.demo',
  'phone': null,
  'accountStatus': 'ACTIVE',
  'licenseCategory': 'B',
  'studentStatus': 'ACTIVE',
  'referentInstructorId': null,
  'version': 0,
};

Map<String, dynamic> erasureJson(String status) => {
      'id': 'e-1',
      'userId': 's-4',
      'status': status,
      'reason': 'déménagement',
      'requestedAt': '2026-12-17T10:00:00Z',
      'version': 0,
    };

void main() {
  late FakeTransport server;

  setUp(() => server = FakeTransport((_) async => jsonResponse(200, {})));

  test('recherche d\'élèves : paramètre q et filtres vides omis', () async {
    server.handler = (_) async => jsonResponse(200, page([studentJson]));
    final repo = AccountAdminRepositoryImpl(AccountAdminRemoteDataSource(server));

    final result = await SearchStudents(repo)(const StudentSearch(text: ' ber ', status: StudentStatus.active));

    expect(result.items.single.fullName, 'Salma Berrada');
    expect(server.requests.single.query, {'q': 'ber', 'status': 'ACTIVE', 'page': '0', 'size': '20'});
  });

  test('inscription au guichet : contact vérifié avant l\'appel', () async {
    final repo = AccountAdminRepositoryImpl(AccountAdminRemoteDataSource(server));
    expect(() => RegisterStudentAtDesk(repo)(const NewStudent(firstName: 'Ali', lastName: 'Bennis', licenseCategory: 'B')),
        throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'CONTACT_REQUIRED')));
    expect(server.requests, isEmpty);

    server.handler = (_) async => jsonResponse(201, studentJson);
    await RegisterStudentAtDesk(repo)(const NewStudent(phone: '0600000000', firstName: 'Ali', lastName: 'Bennis', licenseCategory: 'B'));
    expect((server.requests.single.json! as Map)['phone'], '0600000000');
    expect(server.requests.single.json! as Map, isNot(contains('initialPassword')));
  });

  test('invitation et contacts en attente : lecture et routes', () async {
    final repo = AccountAdminRepositoryImpl(AccountAdminRemoteDataSource(server));
    server.handler = (r) async => r.method == 'GET'
        ? jsonResponse(200, {...studentJson, 'pendingPhone': '+212600000000', 'invitedAt': '2027-01-02T08:30:00Z'})
        : jsonResponse(204, null);
    final s = await repo.student('s-1');
    expect(s.pending.values, {ContactKind.phone: '+212600000000'});
    expect(s.invitedAt, DateTime.utc(2027, 1, 2, 8, 30));

    final contacts = ManageAccountContacts(repo), own = contacts.of(AccountKind.staff, 'i-1');
    await contacts.resendInvitation(AccountKind.student, 's-1');
    await own.sendCode(ContactKind.email);
    await own.confirm(ContactKind.email, '123456');
    await own.cancel(ContactKind.phone);
    expect(server.requests.skip(1).map((r) => '${r.method} ${r.path}'), [
      'POST /api/v1/admin/students/s-1/invitation',
      'POST /api/v1/admin/staff/i-1/contacts/EMAIL/code',
      'POST /api/v1/admin/staff/i-1/contacts/EMAIL/confirm',
      'DELETE /api/v1/admin/staff/i-1/contacts/PHONE',
    ]);
    expect(server.requests[3].json, {'code': '123456'});
  });

  test('personnel et statut de compte', () async {
    server.handler = (r) async => r.method == 'GET'
        ? jsonResponse(200, page([
            {'id': 'i-1', 'role': 'INSTRUCTOR', 'firstName': 'Karim', 'lastName': 'Idrissi', 'accountStatus': 'ACTIVE', 'categories': ['B', 'A'], 'version': 2}
          ]))
        : jsonResponse(204, null);
    final repo = AccountAdminRepositoryImpl(AccountAdminRemoteDataSource(server));
    final staff = await SearchStaff(repo)(role: UserRole.instructor);
    expect(staff.items.single.categories, ['B', 'A']);
    expect(server.requests.first.query['role'], 'INSTRUCTOR');

    await ManageStaff(repo).setAccountStatus('i-1', AccountStatus.disabled);
    expect(server.requests.last.path, '/api/v1/admin/accounts/i-1/status');
    expect(server.requests.last.json, {'status': 'DISABLED'});
  });

  test('audit : filtres en UTC, acteur absent toléré', () async {
    server.handler = (_) async => jsonResponse(200, page([
          {
            'id': 'a-1',
            'occurredAt': '2026-12-18T06:30:00Z',
            'actor': null,
            'module': 'AUTH',
            'action': 'OFF_HOURS_ACCESS',
            'newValues': {'localTime': '06:30'},
          }
        ]));
    final browse = BrowseAuditLog(AuditRepositoryImpl(AuditRemoteDataSource(server)));

    final records = await browse(AuditFilter(from: DateTime.utc(2026, 12, 1), module: 'AUTH'));
    expect(records.items.single.actor, isNull);
    expect(records.items.single.newValues, {'localTime': '06:30'});
    expect(server.requests.single.query, {'from': '2026-12-01T00:00:00.000Z', 'module': 'AUTH', 'page': '0', 'size': '20'});
    expect(() => browse(AuditFilter(from: DateTime(2026, 12, 2), to: DateTime(2026, 12, 1))), throwsA(isA<DomainFailure>()));
  });

  test('horaires : lecture par jour et ouverture à une heure donnée', () async {
    final public = FakeTransport((_) async => jsonResponse(200, {
          'name': 'EduDrive',
          'openingHours': {
            'MONDAY': [
              {'opens': '08:00', 'closes': '12:00'},
              {'opens': '14:00:00', 'closes': '19:00:00'}
            ]
          },
        }));
    final info = await GetSchoolInfo(SettingsRepositoryImpl(SettingsRemoteDataSource(public: public, authorized: server)))();

    final monday = DateTime(2026, 12, 21); // lundi
    expect(info.isOpenAt(monday.add(const Duration(hours: 9))), isTrue);
    expect(info.isOpenAt(monday.add(const Duration(hours: 12))), isFalse, reason: 'fermeture exclue');
    expect(info.isOpenAt(monday.add(const Duration(days: 1, hours: 9))), isFalse, reason: 'mardi fermé');
    expect(server.requests, isEmpty, reason: 'route publique, sans jeton');
    expect({'MONDAY': [{'opens': '08:00', 'closes': '12:00'}]},
        {'MONDAY': [{'opens': '${ClockTime.parse('8:00')}', 'closes': '12:00'}]});
  });

  test('configuration : lieux et relances lus puis renvoyés ; catégories', () async {
    final settings = ManageSettings(SettingsRepositoryImpl(SettingsRemoteDataSource(public: server, authorized: server)));
    Map<String, dynamic> body({bool recent = true}) => {
          'name': 'Atlas',
          'openingHours': <String, dynamic>{},
          'documentTypes': <Object>[],
          'lowBalanceMinutes': 120,
          'expiringWithinDays': 14,
          'version': 2,
          if (recent) 'meetingPoints': [{'id': 'p-1', 'name': 'Gare', 'latitude': 33, 'longitude': -7.5}],
          if (recent) 'reminderDays': [0, 3],
        };
    server.handler = (_) async => jsonResponse(200, body());
    final current = await settings.current();
    expect(current.meetingPoints.single.latitude, 33.0);
    expect(current.reminderDays, [0, 3]);
    await settings.update(
      current,
      SettingsChanges(
        name: 'Atlas',
        openingHours: const {},
        requiredDocuments: const {},
        lowBalanceMinutes: 120,
        expiringWithinDays: 14,
        meetingPoints: [...current.meetingPoints, const MeetingPoint(name: 'Port', latitude: 1, longitude: 2)],
        reminderDays: const [1],
      ),
    );
    final sent = server.requests.last.json! as Map;
    expect(sent['reminderDays'], [1]);
    expect(sent['meetingPoints'], [
      {'id': 'p-1', 'name': 'Gare', 'address': null, 'latitude': 33.0, 'longitude': -7.5},
      {'name': 'Port', 'address': null, 'latitude': 1.0, 'longitude': 2.0},
    ]);

    server.handler = (_) async => jsonResponse(200, body(recent: false));
    final old = await settings.current();
    expect(old.meetingPoints, isEmpty, reason: 'ancien serveur');
    expect(old.reminderDays, isEmpty, reason: 'ancien serveur');

    server.handler = (_) async => jsonResponse(200, [{'code': 'D', 'label': 'Bus', 'active': false}]);
    expect((await settings.setCategoryActive('D', false)).single.active, isFalse);
    final put = server.requests.last;
    expect((put.method, put.path), ('PUT', '/api/v1/admin/license-categories/D'));
    expect(put.json, {'active': false});
  });

  test('dossier : envoi vérifié (type, taille, expiration) puis multipart', () async {
    server.handler = (_) async => jsonResponse(201, {
          'id': 'd-1',
          'type': 'MEDICAL_CERTIFICATE',
          'typeLabel': 'Certificat médical',
          'status': 'PENDING',
          'expiresOn': '2027-06-30',
          'fileName': 'certif.pdf',
          'contentType': 'application/pdf',
          'sizeBytes': 4,
          'uploadedAt': '2026-12-18T09:00:00Z',
          'downloadPath': '/api/v1/me/documents/d-1/content',
          'version': 0,
        });
    final docs = ManageMyDocuments(DossierRepositoryImpl(DossierRemoteDataSource(server)));
    final pdf = LocalFile(name: 'certif.pdf', contentType: 'application/pdf', bytes: Uint8List(4));

    expect(() => docs.upload(DocumentType.nationalId, pdf, expiresOn: DateTime(2027)),
        throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'EXPIRY_NOT_ALLOWED')));
    expect(() => docs.upload(DocumentType.idPhoto, pdf), throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'UNSUPPORTED_FILE_TYPE')));
    expect(() => docs.upload(DocumentType.other, LocalFile(name: 'x.pdf', contentType: 'application/pdf', bytes: Uint8List(LocalFile.maxDocumentBytes + 1))),
        throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'FILE_TOO_LARGE')));

    final doc = await docs.upload(DocumentType.medicalCertificate, pdf, expiresOn: DateTime(2027, 6, 30));
    expect(doc.status, DocumentStatus.pending);
    final r = server.requests.single;
    expect(r.fields, {'type': 'MEDICAL_CERTIFICATE', 'expiresOn': '2027-06-30'});
    expect(r.files.single.field, 'file');
  });

  test('téléchargement : nom tiré de Content-Disposition, chemin hors API refusé', () async {
    server.handler = (_) async => ApiResponse(
        statusCode: 200,
        bodyBytes: Uint8List.fromList([1, 2, 3]),
        headers: {'content-type': 'application/zip', 'content-disposition': "attachment; filename*=UTF-8''mes-donn%C3%A9es.zip"});
    final privacy = ManageMyPersonalData(PrivacyRepositoryImpl(PrivacyRemoteDataSource(server)));
    final zip = await privacy.export();
    expect(zip.fileName, 'mes-données.zip');
    expect(zip.contentType, 'application/zip');
    expect(zip.bytes, [1, 2, 3]);

    final dossier = DossierRepositoryImpl(DossierRemoteDataSource(server));
    expect(() => dossier.download('https://ailleurs.example/x'), throwsA(isA<DomainFailure>()));
  });

  test('effacement : l\'élève demande, l\'admin ne valide que sans empêchement', () async {
    server.handler = (r) async => switch ((r.method, r.path)) {
          ('GET', '/api/v1/me/erasure-request') => apiError(404, 'NO_ERASURE_REQUEST'),
          ('GET', '/api/v1/admin/erasure-requests/e-1') => jsonResponse(200, {
              'item': {'request': erasureJson('REQUESTED'), 'firstName': 'Omar', 'lastName': 'Tazi', 'contact': '0611111111'},
              'blockers': {'planning': ['Leçon à venir le 22/12']},
            }),
          _ => jsonResponse(200, erasureJson('REJECTED')),
        };
    final privacy = PrivacyRepositoryImpl(PrivacyRemoteDataSource(server));
    expect(await ManageMyPersonalData(privacy).currentRequest(), isNull);

    final decide = DecideErasureRequests(privacy);
    final review = await decide.review('e-1');
    expect(review.canApprove, isFalse);
    expect(() => decide.approve(review), throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'ERASURE_BLOCKED')));

    final rejected = await decide.reject(review.item.request, reason: ' leçon prévue ');
    expect(rejected.status, ErasureStatus.rejected);
    expect(server.requests.last.json, {'expectedVersion': 0, 'reason': 'leçon prévue'});
  });
}
