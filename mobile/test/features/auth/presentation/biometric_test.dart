import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/biometric_preferences.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/session.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/repositories/biometrics.dart';
import 'package:edudrive_mobile/features/auth/presentation/state/biometric_controller.dart';
import 'package:edudrive_mobile/features/auth/presentation/widgets/biometric_widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';
import '../secure_session_store_test.dart' show FakeVault;

const prompt = (title: 'titre', reason: 'raison', cancel: 'annuler');

final opened = Session(
  accessToken: 'a2',
  refreshToken: 'r2',
  expiresAt: DateTime.utc(2030),
  user: const AuthUser(id: 'u-1', firstName: 'Salma', lastName: 'Berrada', role: UserRole.student),
);

class BrokenPreferences extends InMemoryBiometricPreferences {
  @override
  Future<String?> enabledFor() async => throw Exception('Keystore indisponible');
}

void main() {
  late FakeAuthenticator sensor;
  late InMemoryBiometricPreferences choice;
  late int refreshes;
  late Future<Session?> Function() refresh;

  BiometricController build([BiometricPreferences? preferences]) => BiometricController(
        authenticator: sensor,
        preferences: preferences ?? choice,
        refresh: () {
          refreshes++;
          return refresh();
        },
      );

  setUp(() {
    sensor = FakeAuthenticator();
    choice = InMemoryBiometricPreferences();
    refreshes = 0;
    refresh = () async => opened;
  });

  group('au lancement', () {
    test('verrouille seulement le compte qui a activé l’option', () async {
      expect(await build().lock('u-1'), isFalse);
      choice.enabled = 'u-2';
      expect(await build().lock('u-1'), isFalse);
      choice.enabled = 'u-1';
      expect(await build().lock('u-1'), isTrue);
    });

    test('choix illisible : la session reste fermée', () async {
      expect(await build(BrokenPreferences()).lock('u-1'), isTrue);
    });

    test('identité confirmée puis session renouvelée', () async {
      choice.enabled = 'u-1';
      final c = build();
      await c.lock('u-1');
      expect(await c.unlock(prompt), isTrue);
      expect((refreshes, c.locked, c.failure), (1, false, null));
      expect(sensor.prompts, [prompt]);
    });

    for (final (name, arrange, failure, calls) in <(String, void Function(), UnlockFailure, int)>[
      ('annulation ou échec', () => sensor.accept = false, UnlockFailure.refused, 0),
      ('empreintes supprimées du téléphone', () => sensor.available = false, UnlockFailure.unavailable, 0),
      ('refresh refusé', () => refresh = () async => null, UnlockFailure.sessionExpired, 1),
      ('hors ligne', () => refresh = () async => throw networkDown, UnlockFailure.network, 1),
      (
        'erreur du serveur',
        () => refresh = () async => throw const DomainFailure(code: 'X', message: 'x', statusCode: 500),
        UnlockFailure.sessionExpired,
        1
      ),
    ]) {
      test('$name : retour à la connexion classique', () async {
        choice.enabled = 'u-1';
        arrange();
        final c = build();
        await c.lock('u-1');
        expect(await c.unlock(prompt), isFalse);
        expect((c.failure, refreshes, c.locked), (failure, calls, false));
        expect(choice.enabled, 'u-1', reason: 'l’option reste pour le prochain lancement');
      });
    }
  });

  group('activation', () {
    test('proposée une seule fois, après une connexion', () async {
      final c = build();
      await c.sessionOpened('u-1', justSignedIn: false);
      expect(c.offering, isFalse);
      await c.sessionOpened('u-1', justSignedIn: true);
      expect(c.offering, isTrue);
      await c.dismissOffer();
      expect((c.offering, c.enabled, choice.enabled), (false, false, null));
      await c.sessionOpened('u-1', justSignedIn: true);
      expect(c.offering, isFalse);
    });

    test('jamais proposée sans capteur', () async {
      sensor.available = false;
      final c = build();
      await c.sessionOpened('u-1', justSignedIn: true);
      expect((c.offering, c.available), (false, false));
    });

    test('exige une vérification réussie', () async {
      final c = build();
      await c.sessionOpened('u-1', justSignedIn: true);
      sensor.accept = false;
      expect(await c.enable(prompt), isFalse);
      expect((c.enabled, choice.enabled), (false, null));
      sensor.accept = true;
      expect(await c.enable(prompt), isTrue);
      expect((c.enabled, choice.enabled, c.offering), (true, 'u-1', false));
      await c.disable();
      expect((c.enabled, choice.enabled), (false, null));
    });

    test('sans session : refusée ; oubliée à la déconnexion', () async {
      final c = build();
      expect(await c.enable(prompt), isFalse);
      await c.sessionOpened('u-1', justSignedIn: true);
      await c.enable(prompt);
      await c.forget();
      c.sessionClosed();
      expect((c.enabled, choice.enabled), (false, null));
    });
  });

  test('le coffre ne garde que l’identifiant du compte', () async {
    final vault = FakeVault(), preferences = SecureBiometricPreferences(vault);
    await preferences.enable('u-1');
    await preferences.markOffered('u-1');
    expect(vault.values, {
      SecureBiometricPreferences.enabledKey: 'u-1',
      SecureBiometricPreferences.offeredKey: 'u-1',
    });
    await preferences.disable();
    expect(await preferences.enabledFor(), isNull);
  });

  Widget app(Widget home) => MaterialApp(
        locale: const Locale('fr'),
        supportedLocales: AppStrings.supported,
        localizationsDelegates: const [AppStrings.delegate, ...GlobalMaterialLocalizations.delegates],
        home: home,
      );

  testWidgets('écran verrouillé : demande immédiate, puis connexion si elle échoue', (tester) async {
    choice.enabled = 'u-1';
    sensor.accept = false;
    final c = build();
    await c.lock('u-1');
    await tester.pumpWidget(app(BiometricGate(controller: c, login: const Scaffold(body: Text('connexion')))));
    expect(find.text('connexion'), findsNothing);
    await tester.pumpAndSettle();
    expect(sensor.prompts.single.reason, 'Confirmez votre identité pour ouvrir votre session.');
    expect(find.text('connexion'), findsOneWidget);
    expect(find.textContaining('Identité non confirmée'), findsOneWidget);
  });

  testWidgets('sans verrou : connexion classique, aucune demande', (tester) async {
    await tester.pumpWidget(app(BiometricGate(controller: build(), login: const Text('connexion'))));
    await tester.pumpAndSettle();
    expect(find.text('connexion'), findsOneWidget);
    expect(sensor.prompts, isEmpty);
  });

  testWidgets('la proposition s’affiche sous l’application et active l’option', (tester) async {
    final f = M1Fixture();
    await f.biometrics.sessionOpened('u-1', justSignedIn: true);
    await tester.pumpWidget(f.app('/'));
    await tester.pumpAndSettle();
    expect(find.text('accueil'), findsOneWidget);
    expect(find.byKey(const Key('biometric-offer')), findsOneWidget);
    await tester.tap(find.text('Activer'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('biometric-offer')), findsNothing);
    expect(f.biometricPreferences.enabled, 'u-1');
  });
}
