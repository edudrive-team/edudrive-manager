import 'dart:convert';

import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/auth_remote_data_source.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/data/repositories/auth_repository_impl.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/login_outcome.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/totp_enrollment_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/state/totp_enrollment_controller.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/fake_transport.dart';

/// PNG 1×1 valide, pour que Image.memory puisse le décoder.
final qrPng = base64Encode(base64Decode(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=='));
final codes = List.generate(10, (i) => 'ABCD-EF$i$i');

void main() {
  final now = DateTime.utc(2026, 12, 20, 9);
  final challenge = MfaChallenge(token: 'c1', step: SecondFactorStep.enrollment, expiresAt: now.add(const Duration(minutes: 5)));
  late FakeTransport server;
  late InMemorySessionStore store;
  late AuthRepositoryImpl repository;

  setUp(() {
    store = InMemorySessionStore();
    server = FakeTransport((r) async => switch (r.path) {
          '/api/v1/auth/totp/enrollment' => jsonResponse(200, {
              'secret': 'JBSWY3DPEHPK3PXP',
              'otpauthUri': 'otpauth://totp/EduDrive%20Manager:admin',
              'qrCode': 'data:image/png;base64,$qrPng',
            }),
          '/api/v1/auth/totp/enrollment/confirm' => (r.json! as Map)['code'] == '123456'
              ? jsonResponse(200, {'session': sessionJson('a1', 'r1', role: 'ADMIN'), 'recoveryCodes': codes})
              : apiError(400, 'INVALID_TOTP_CODE', 'Code incorrect.'),
          _ => apiError(404, 'NOT_FOUND'),
        });
    repository = AuthRepositoryImpl(remote: AuthRemoteDataSource(public: server, authorized: server), store: store);
  });

  TotpEnrollmentController controller({DateTime? at}) =>
      TotpEnrollmentController(challenge: challenge, enrollTotp: EnrollTotp(repository), clock: () => at ?? now);

  group('contrôleur', () {
    test('QR obtenu, mauvais code puis bon code : session ouverte seulement après les codes', () async {
      final c = controller();
      await c.start();
      expect(c.phase, EnrollmentPhase.scan);
      expect(c.groupedSecret, 'JBSW Y3DP EHPK 3PXP');

      await c.confirm('000000');
      expect(c.phase, EnrollmentPhase.scan);
      expect(c.error, 'Code incorrect.');

      await c.confirm('12 34 56');
      expect(c.phase, EnrollmentPhase.recoveryCodes);
      expect(c.recoveryCodes, codes);
      expect(await store.read(), isNull);

      await c.finish();
      expect(c.phase, EnrollmentPhase.recoveryCodes, reason: 'il faut confirmer que les codes sont conservés');
      c.codesSaved = true;
      await c.finish();
      expect(c.phase, EnrollmentPhase.done);
      expect((await store.read())!.user.role, UserRole.admin);
    });

    test('format invalide refusé sans appel au serveur', () async {
      final c = controller();
      await c.start();
      server.requests.clear();
      await c.confirm('12a');
      expect(c.error, 'Le code comporte 6 chiffres.');
      expect(server.requests, isEmpty);
    });

    test('jeton d\'étape expiré : retour à la connexion', () async {
      final c = controller(at: challenge.expiresAt);
      await c.start();
      expect(c.phase, EnrollmentPhase.expired);
      expect(server.requests, isEmpty);
    });

    test('jeton refusé par le serveur (401) : expiré', () async {
      server.handler = (_) async => apiError(401, 'INVALID_CHALLENGE', 'Étape expirée, reconnectez-vous.');
      final c = controller();
      await c.start();
      expect(c.phase, EnrollmentPhase.expired);
      expect(c.error, 'Étape expirée, reconnectez-vous.');
    });

    test('réseau coupé : échec avec nouvel essai possible', () async {
      final ok = server.handler;
      server.handler = (_) async => throw const DomainFailure.network('coupé');
      final c = controller();
      await c.start();
      expect(c.phase, EnrollmentPhase.failed);
      server.handler = ok;
      await c.start();
      expect(c.phase, EnrollmentPhase.scan);
    });
  });

  testWidgets('parcours complet à l\'écran', (tester) async {
    var cancelled = false;
    await tester.pumpWidget(MaterialApp(
      localizationsDelegates: const [AppStrings.delegate, ...GlobalMaterialLocalizations.delegates],
      supportedLocales: AppStrings.supported,
      locale: const Locale('fr'),
      home: TotpEnrollmentPage(
        challenge: challenge,
        enrollTotp: EnrollTotp(repository),
        onCancel: () => cancelled = true,
        clock: () => now,
      ),
    ));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('totp-qr')), findsOneWidget);
    expect(find.text('JBSW Y3DP EHPK 3PXP'), findsOneWidget);

    await tester.enterText(find.byKey(const Key('totp-code')), '999999');
    await tester.ensureVisible(find.byKey(const Key('totp-confirm')));
    await tester.tap(find.byKey(const Key('totp-confirm')));
    await tester.pumpAndSettle();
    expect(find.text('Code incorrect.'), findsOneWidget);

    await tester.enterText(find.byKey(const Key('totp-code')), '123456');
    await tester.ensureVisible(find.byKey(const Key('totp-confirm')));
    await tester.tap(find.byKey(const Key('totp-confirm')));
    await tester.pumpAndSettle();

    for (final c in codes) {
      expect(find.text(c), findsOneWidget);
    }
    expect(find.text('Annuler'), findsNothing, reason: 'on ne quitte pas sans les codes');
    final enter = find.byKey(const Key('enter-app'));
    expect(tester.widget<FilledButton>(enter).onPressed, isNull);

    await tester.ensureVisible(find.byKey(const Key('codes-saved')));
    await tester.tap(find.byKey(const Key('codes-saved')));
    await tester.pump();
    await tester.ensureVisible(enter);
    await tester.tap(enter);
    await tester.pumpAndSettle();

    expect((await store.read())!.accessToken, 'a1');
    expect(cancelled, isFalse);
  });

  testWidgets('Annuler ramène à la connexion', (tester) async {
    var cancelled = false;
    await tester.pumpWidget(MaterialApp(
      localizationsDelegates: const [AppStrings.delegate, ...GlobalMaterialLocalizations.delegates],
      supportedLocales: AppStrings.supported,
      locale: const Locale('fr'),
      home: TotpEnrollmentPage(
          challenge: challenge, enrollTotp: EnrollTotp(repository), onCancel: () => cancelled = true, clock: () => now),
    ));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Annuler'));
    expect(cancelled, isTrue);
  });
}
