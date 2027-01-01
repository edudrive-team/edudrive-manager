import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/login_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/register_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/totp_enrollment_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

void main() {
  final button = find.byKey(const Key('google-sign-in'));

  Future<void> openLogin(WidgetTester tester, AuthFixture f, {Locale locale = const Locale('fr')}) =>
      f.open(tester, LoginPage(auth: AuthUseCases(f.repository, google: f.google)), locale: locale);

  Future<void> openRegister(WidgetTester tester, AuthFixture f) async {
    await openLogin(tester, f);
    await tester.tap(find.text('Créer un compte élève'));
    await tester.pumpAndSettle();
    expect(find.byType(RegisterPage), findsOneWidget);
  }

  Future<void> google(WidgetTester tester) async {
    await tester.tap(button);
    await tester.pumpAndSettle();
  }

  Map<String, Object> challenge(String step) =>
      {'mfaRequired': true, 'step': step, 'challengeToken': 'c1', 'expiresIn': 300};

  for (final (name, open) in [('connexion', openLogin), ('inscription', openRegister)]) {
    testWidgets('$name : jeton envoyé au serveur, session ouverte, catégorie à choisir', (tester) async {
      final f = AuthFixture();
      f.replies['oauth/google'] = (_) => jsonResponse(200, {...sessionJson('a1', 'r1'), 'accountCreated': true});
      await open(tester, f);
      await google(tester);
      expect(f.paths, ['oauth/google']);
      expect(f.lastBody, {'idToken': 'jeton-google'});
      expect((await f.store.read())!.accessToken, 'a1');
      expect(find.textContaining('Choisissez votre catégorie de permis'), findsOneWidget);
    });

    testWidgets('$name : annulation signalée, rien n’est envoyé', (tester) async {
      final f = AuthFixture()..google.token = null;
      await open(tester, f);
      await google(tester);
      expect(find.text('Connexion avec Google annulée.'), findsOneWidget);
      expect(f.requests, isEmpty);
      expect(tester.widget<OutlinedButton>(button).onPressed, isNotNull, reason: 'nouvel essai possible');
    });

    testWidgets('$name : panne de Google sur l’appareil', (tester) async {
      final f = AuthFixture()
        ..google.failure = const DomainFailure(code: 'GOOGLE_SIGN_IN_FAILED', message: 'panne');
      await open(tester, f);
      await google(tester);
      expect(find.textContaining('Connexion avec Google impossible'), findsOneWidget);
      expect(f.requests, isEmpty);
    });

    testWidgets('$name : pas de bouton sans client ID', (tester) async {
      final f = AuthFixture()..google.isAvailable = false;
      await open(tester, f);
      expect(button, findsNothing);
    });

    testWidgets('$name : un administrateur passe par le code TOTP', (tester) async {
      final f = AuthFixture();
      f.replies['oauth/google'] = (_) => jsonResponse(200, challenge('TOTP'));
      f.replies['login/totp'] = (_) => jsonResponse(200, sessionJson('a1', 'r1', role: 'ADMIN'));
      await open(tester, f);
      await google(tester);
      expect(await f.store.read(), isNull);
      await tester.enterText(find.byKey(const Key('second-factor-code')), '123456');
      await submit(tester);
      expect(f.lastBody, {'challengeToken': 'c1', 'code': '123456'});
      expect((await f.store.read())!.user.role, UserRole.admin);
    });
  }

  testWidgets('administrateur sans second facteur : activation TOTP', (tester) async {
    final f = AuthFixture();
    f.replies['oauth/google'] = (_) => jsonResponse(200, challenge('TOTP_ENROLLMENT'));
    f.replies['totp/enrollment'] = (_) => apiError(503, 'UNAVAILABLE');
    await openLogin(tester, f);
    await google(tester);
    expect(find.byType(TotpEnrollmentPage), findsOneWidget);
  });

  testWidgets('compte existant : aucun rappel de catégorie', (tester) async {
    final f = AuthFixture();
    f.replies['oauth/google'] = (_) => jsonResponse(200, {...sessionJson('a1', 'r1'), 'accountCreated': false});
    await openLogin(tester, f);
    await google(tester);
    expect(await f.store.read(), isNotNull);
    expect(find.byType(SnackBar), findsNothing);
  });

  for (final (status, code, locale, message) in [
    (401, 'INVALID_OAUTH_TOKEN', 'fr', 'Google n’a pas pu confirmer votre identité. Réessayez.'),
    (401, 'OAUTH_EMAIL_NOT_VERIFIED', 'en', 'The email address of this Google account is not verified.'),
    (403, 'OAUTH_ACCOUNT_MISMATCH', 'en', 'This account is linked to another Google account: contact the school office.'),
    (503, 'OAUTH_NOT_CONFIGURED', 'ar', 'تسجيل الدخول باستخدام Google غير متاح حاليًا.'),
    (503, 'OAUTH_UNAVAILABLE', 'fr', 'La connexion avec Google est indisponible pour le moment.'),
  ]) {
    testWidgets('$code traduit ($locale)', (tester) async {
      final f = AuthFixture();
      f.replies['oauth/google'] = (_) => apiError(status, code, 'message du serveur');
      await openLogin(tester, f, locale: Locale(locale));
      await google(tester);
      expect(find.text(message), findsOneWidget);
      expect(await f.store.read(), isNull);
    });
  }

  testWidgets('compte désactivé : refus affiché', (tester) async {
    final f = AuthFixture();
    f.replies['oauth/google'] = (_) => apiError(403, 'ACCOUNT_DISABLED');
    await openLogin(tester, f);
    await google(tester);
    expect(find.byKey(const Key('auth-error')), findsOneWidget);
    expect(await f.store.read(), isNull);
  });
}
