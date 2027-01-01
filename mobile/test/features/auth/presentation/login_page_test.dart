import 'dart:async';

import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/activation_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/login_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/register_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/totp_enrollment_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

Map<String, Object> challenge(String step) =>
    {'mfaRequired': true, 'step': step, 'challengeToken': 'c1', 'expiresIn': 300};

void main() {
  final code = find.byKey(const Key('second-factor-code'));

  Future<void> open(WidgetTester tester, AuthFixture f, {Locale locale = const Locale('fr')}) =>
      f.open(tester, LoginPage(auth: AuthUseCases(f.repository, google: f.google)), locale: locale);

  Future<void> signIn(WidgetTester tester) async {
    await tester.enterText(field('Email'), 'salma@exemple.ma');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);
  }

  testWidgets('élève : session ouverte et annoncée à l’application', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => jsonResponse(200, sessionJson('a1', 'r1'));
    final roles = <UserRole?>[];
    final listener = f.repository.sessionChanges.listen((s) => roles.add(s?.user.role));
    addTearDown(listener.cancel);
    await open(tester, f);
    await signIn(tester);
    expect(f.lastBody, {'identifier': 'salma@exemple.ma', 'password': 'Conduite#2026'});
    expect(roles, [UserRole.student]);
  });

  testWidgets('mauvais mot de passe : message propre à la connexion, pas « session expirée »', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => apiError(401, 'INVALID_CREDENTIALS');
    await open(tester, f);
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsNWidgets(2));
    expect(f.server.requests, isEmpty);

    await signIn(tester);
    expect(find.textContaining('Identifiant ou mot de passe incorrect'), findsOneWidget);
    expect(find.text('Activer mon compte'), findsNothing);
  });

  testWidgets('double appui : une seule demande de connexion', (tester) async {
    final f = AuthFixture();
    final reply = Completer<void>();
    f.server.handler = (_) async {
      await reply.future;
      return jsonResponse(200, sessionJson('a1', 'r1'));
    };
    await open(tester, f);
    await tester.enterText(field('Email'), 'salma@exemple.ma');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await tester.tap(find.byKey(const Key('auth-submit')));
    await tester.tap(find.byKey(const Key('auth-submit')));
    await tester.pump();
    reply.complete();
    await tester.pumpAndSettle();
    expect(f.server.requests, hasLength(1));
  });

  testWidgets('admin : mauvais code, puis code de secours accepté', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => jsonResponse(200, challenge('TOTP'));
    f.replies['login/totp'] = (body) => body['code'] == 'ABCD-EF23'
        ? jsonResponse(200, sessionJson('a1', 'r1', role: 'ADMIN'))
        : apiError(401, 'INVALID_TOTP_CODE');
    await open(tester, f);
    await signIn(tester);
    expect(await f.store.read(), isNull);

    final calls = f.paths.length;
    await tester.enterText(code, '12345');
    await submit(tester);
    expect(find.text('6 chiffres, ou un code de secours (ABCD-EF23).'), findsOneWidget);
    expect(f.paths, hasLength(calls), reason: 'aucun essai consommé');
    await tester.enterText(code, '000000');
    await submit(tester);
    expect(find.text('Code incorrect.'), findsOneWidget);
    expect(code, findsOneWidget);

    await tester.enterText(code, 'ABCD-EF23');
    await submit(tester);
    expect(f.lastBody, {'challengeToken': 'c1', 'code': 'ABCD-EF23'});
    expect((await f.store.read())!.user.role, UserRole.admin);
  });

  testWidgets('admin : étape expirée, retour au mot de passe avec le motif', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => jsonResponse(200, challenge('TOTP'));
    f.replies['login/totp'] = (_) => apiError(401, 'INVALID_MFA_CHALLENGE');
    await open(tester, f);
    await signIn(tester);
    await tester.enterText(code, '123456');
    await submit(tester);
    expect(find.textContaining('Étape expirée'), findsOneWidget);
    expect(find.text('salma@exemple.ma'), findsOneWidget);
    expect(find.text('Conduite#2026'), findsNothing);
  });

  testWidgets('admin : le bouton retour du téléphone revient au mot de passe', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => jsonResponse(200, challenge('TOTP'));
    await open(tester, f);
    await signIn(tester);
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(code, findsNothing);
    expect(find.text('Se connecter'), findsOneWidget);
  });

  testWidgets('admin sans second facteur : activation TOTP, et Annuler revient à la connexion', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => jsonResponse(200, challenge('TOTP_ENROLLMENT'));
    f.replies['totp/enrollment'] = (_) => apiError(503, 'UNAVAILABLE');
    await open(tester, f);
    await signIn(tester);
    expect(find.byType(TotpEnrollmentPage), findsOneWidget);
    expect(f.lastBody, {'challengeToken': 'c1'});

    await tester.tap(find.text('Annuler'));
    await tester.pumpAndSettle();
    expect(find.text('Se connecter'), findsOneWidget);
  });

  testWidgets('compte pas encore activé : activation proposée, déjà remplie', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => apiError(403, 'ACCOUNT_NOT_ACTIVATED');
    await open(tester, f);
    await signIn(tester);
    await tester.tap(find.text('Activer mon compte'));
    await tester.pumpAndSettle();
    final page = tester.widget<ActivationPage>(find.byType(ActivationPage));
    expect((page.identifier, page.password), ('salma@exemple.ma', 'Conduite#2026'));
  });

  testWidgets('mot de passe oublié jusqu’au bout, puis inscription', (tester) async {
    final f = AuthFixture();
    await open(tester, f);
    await tester.tap(find.text('Mot de passe oublié ?'));
    await tester.pumpAndSettle();
    await tester.enterText(field('Email'), 'salma@exemple.ma');
    await submit(tester);
    await tester.enterText(field('Code à 6 chiffres'), '123456');
    await tester.enterText(field('Nouveau mot de passe'), 'Nouveau#2026');
    await submit(tester);
    expect(find.text('Mot de passe modifié. Connectez-vous.'), findsOneWidget);

    await tester.tap(find.text('Créer un compte élève'));
    await tester.pumpAndSettle();
    expect(find.byType(RegisterPage), findsOneWidget);
  });

  testWidgets('connexion par téléphone ; le contact rouvre son propre champ', (tester) async {
    final f = AuthFixture();
    f.replies['login'] = (_) => jsonResponse(200, sessionJson('a1', 'r1'));
    await open(tester, f);
    await chooseContact(tester, 'Téléphone');
    await tester.enterText(field('Téléphone'), '06 98 76 54 32');
    await tester.tap(find.text('Mot de passe oublié ?'));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(TextFormField, '06 98 76 54 32'), findsOneWidget);
    expect(field('Email'), findsNothing);
    Navigator.of(tester.element(find.byKey(const Key('auth-submit')))).pop();
    await tester.pumpAndSettle();
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);
    expect(f.lastBody['identifier'], '06 98 76 54 32');
  });

  testWidgets('en arabe : textes traduits, de droite à gauche', (tester) async {
    final f = AuthFixture();
    await open(tester, f, locale: const Locale('ar'));
    expect(find.text('تسجيل الدخول'), findsOneWidget);
    expect(Directionality.of(tester.element(find.text('دخول'))), TextDirection.rtl);
  });
}
