import 'dart:typed_data';

import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/auth_remote_data_source.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/data/models/auth_models.dart';
import 'package:edudrive_mobile/features/auth/data/repositories/auth_repository_impl.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/login_outcome.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:flutter_test/flutter_test.dart';

import '../../support/auth_app.dart' show FakeGoogleIdentity;
import '../../support/fake_transport.dart';

void main() {
  final now = DateTime.utc(2026, 12, 18, 9);
  late FakeTransport server;
  late InMemorySessionStore store;
  late AuthRepositoryImpl repository;

  setUp(() {
    store = InMemorySessionStore();
    server = FakeTransport((_) async => jsonResponse(204, null));
    final remote = AuthRemoteDataSource(public: server, authorized: server, clock: () => now);
    repository = AuthRepositoryImpl(remote: remote, store: store);
  });

  test('connexion élève : session ouverte, enregistrée et annoncée', () async {
    server.handler = (_) async => jsonResponse(200, sessionJson('a1', 'r1'));
    final announced = repository.sessionChanges.first;

    final outcome = await Login(repository)(identifier: '  salma@edudrive.demo ', password: 'Demo2026!');

    expect(outcome, isA<SignedIn>());
    final s = (outcome as SignedIn).session;
    expect(s.expiresAt, now.add(const Duration(minutes: 15)));
    expect(s.user.role, UserRole.student);
    expect((await store.read())!.accessToken, 'a1');
    expect((await announced)!.refreshToken, 'r1');
    expect(server.requests.single.json, {'identifier': 'salma@edudrive.demo', 'password': 'Demo2026!'});
  });

  test('connexion admin : second facteur exigé, aucune session enregistrée', () async {
    server.handler = (_) async =>
        jsonResponse(200, {'mfaRequired': true, 'step': 'TOTP_ENROLLMENT', 'challengeToken': 'c1', 'expiresIn': 300});

    final outcome = await repository.login(identifier: 'admin@edudrive.demo', password: 'Demo2026!');

    final challenge = (outcome as SecondFactorRequired).challenge;
    expect(challenge.step, SecondFactorStep.enrollment);
    expect(challenge.expiresAt, now.add(const Duration(minutes: 5)));
    expect(await store.read(), isNull);
    expect(() => VerifySecondFactor(repository)(challenge: challenge, code: '123456'),
        throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'ENROLLMENT_REQUIRED')));
  });

  test('second facteur puis activation TOTP : QR décodé et codes de secours', () async {
    server.handler = (r) async => switch (r.path) {
          '/api/v1/auth/totp/enrollment' => jsonResponse(200, {
              'secret': 'JBSWY3DPEHPK3PXP',
              'otpauthUri': 'otpauth://totp/x',
              'qrCode': 'data:image/png;base64,iVBORw0KGgo=',
            }),
          _ => jsonResponse(200, {'session': sessionJson('a2', 'r2', role: 'ADMIN'), 'recoveryCodes': ['ABCD-EF23']}),
        };
    final challenge = MfaChallenge(token: 'c1', step: SecondFactorStep.enrollment, expiresAt: DateTime(2030));

    final enrollment = await EnrollTotp(repository).start(challenge);
    expect(enrollment.qrCodePng.sublist(0, 4), [0x89, 0x50, 0x4E, 0x47]); // signature PNG
    final done = await EnrollTotp(repository).confirm(challenge: challenge, code: ' 123 456 ');
    expect(done.recoveryCodes, ['ABCD-EF23']);
    expect(await store.read(), isNull, reason: 'session fermée tant que les codes ne sont pas montrés');

    await EnrollTotp(repository).finish(done);
    expect((await store.read())!.user.role, UserRole.admin);
    expect(server.requests.last.json, {'challengeToken': 'c1', 'code': '123456'});
  });

  test('erreur de l\'API traduite avec son code métier', () async {
    server.handler = (_) async => apiError(401, 'INVALID_CREDENTIALS', 'Identifiant ou mot de passe incorrect.');
    expect(
        () => repository.login(identifier: 'x', password: 'y'),
        throwsA(isA<DomainFailure>()
            .having((f) => f.code, 'code', 'INVALID_CREDENTIALS')
            .having((f) => f.isUnauthenticated, '401', isTrue)));
  });

  test('déconnexion : locale même si le serveur est injoignable', () async {
    await store.write(SessionModel.fromJson(sessionJson('a1', 'r1'), receivedAt: now));
    server.handler = (_) async => throw const DomainFailure.network('coupé');

    await Logout(repository)();

    expect(await store.read(), isNull);
    expect(server.requests.single.json, {'refreshToken': 'r1'});
  });

  test('profil : téléphone vidé envoyé, catégorie envoyée seulement si elle change, verrou relu', () async {
    Map<String, dynamic> me({bool? locked}) => {
          'id': 'u-1',
          'role': 'STUDENT',
          'firstName': 'Salma',
          'lastName': 'Berrada',
          'email': 'salma@exemple.ma',
          'phone': '+212612345678',
          'version': 3,
          'student': {'licenseCategory': 'B', 'status': 'ACTIVE', 'licenseCategoryLocked': ?locked},
        };
    server.handler = (_) async => jsonResponse(200, me(locked: true));
    final profile = await repository.myProfile();
    expect(profile.student!.licenseCategoryLocked, isTrue);

    server.requests.clear();
    final update = UpdateMyProfile(repository);
    await update(profile, firstName: ' Salma ', lastName: 'Berrada', email: ' salma@exemple.ma', phone: '', licenseCategory: 'B');
    await update(profile,
        firstName: 'Salma', lastName: 'Berrada', email: 'autre@exemple.ma', phone: '0612345678', licenseCategory: 'A', currentPassword: 'Secret123!');
    expect([for (final r in server.requests) (r.method, r.path)],
        everyElement(('PUT', '/api/v1/me')));
    expect([for (final r in server.requests) r.json], [
      {'expectedVersion': 3, 'firstName': 'Salma', 'lastName': 'Berrada', 'email': 'salma@exemple.ma', 'phone': ''},
      {
        'expectedVersion': 3,
        'firstName': 'Salma',
        'lastName': 'Berrada',
        'email': 'autre@exemple.ma',
        'phone': '0612345678',
        'licenseCategory': 'A',
        'currentPassword': 'Secret123!',
      },
    ]);

    server.handler = (_) async => jsonResponse(200, {...me(), 'hasPassword': false});
    final google = await repository.myProfile();
    expect(google.hasPassword, isFalse);
    await UpdateMyProfile(repository, FakeGoogleIdentity())(google,
        firstName: 'Salma', lastName: 'Berrada', email: '', phone: '0612345678', currentPassword: 'ignoré');
    expect(server.requests.last.json! as Map, containsPair('googleIdToken', 'jeton-google'));
    expect(server.requests.last.json! as Map, isNot(contains('currentPassword')));

    server.handler = (_) async => jsonResponse(200, me());
    expect((await repository.myProfile()).student!.licenseCategoryLocked, isFalse, reason: 'ancien serveur');
  });

  test('session : stockage local aller-retour', () {
    final s = SessionModel.fromJson(sessionJson('a1', 'r1', role: 'SECRETARY'), receivedAt: now);
    final back = SessionModel.fromStorage(SessionModel.toStorage(s));
    expect(back.accessToken, 'a1');
    expect(back.expiresAt, s.expiresAt);
    expect(back.user.role, UserRole.secretary);
  });

  test('règles de mot de passe identiques au serveur', () {
    expect(passwordProblems('Demo2026!'), isEmpty);
    expect(passwordProblems('court'), containsAll(['8 caractères minimum', 'une majuscule', 'un chiffre', 'un caractère spécial']));
    expect(() => RegisterStudent(repository)(
            identifier: 'a@b.ma', password: 'motdepasse', firstName: 'Ali', lastName: 'Bennis', licenseCategory: 'B'),
        throwsA(isA<DomainFailure>().having((f) => f.code, 'code', 'WEAK_PASSWORD')));
  });

  test('corps d\'erreur non JSON : code générique selon le statut', () {
    final f = failureOf(ApiResponse(statusCode: 503, bodyBytes: Uint8List.fromList('<html>'.codeUnits)));
    expect(f.code, 'SERVER_ERROR');
  });
}
