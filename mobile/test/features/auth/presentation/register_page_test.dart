import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/activation_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/register_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

void main() {
  Future<void> choose(WidgetTester tester, String category) async {
    await tester.tap(find.byKey(const Key('register-category')));
    await tester.pumpAndSettle();
    await tester.tap(find.text(category).last);
    await tester.pumpAndSettle();
  }

  Future<AuthFixture> open(WidgetTester tester, {AuthFixture? fixture}) async {
    final f = fixture ?? AuthFixture();
    await f.open(
      tester,
      RegisterPage(
        registerStudent: RegisterStudent(f.repository),
        activateAccount: ActivateAccount(f.repository),
        offeredCategories: GetOfferedCategories(f.repository),
        googleLogin: GoogleLogin(f.repository, f.google),
      ),
    );
    await tester.enterText(field('Prénom'), 'Salma');
    await tester.enterText(field('Nom'), 'Berrada');
    await chooseContact(tester, 'Téléphone');
    await tester.enterText(field('Téléphone'), ' 0612345678 ');
    return f;
  }

  test('règles du mot de passe : celles du serveur (§3.1.1 et limite BCrypt)', () {
    expect(brokenPasswordRules(''),
        {PasswordRule.length, PasswordRule.uppercase, PasswordRule.digit, PasswordRule.special});
    expect(brokenPasswordRules('Conduite#2026'), isEmpty);
    expect(brokenPasswordRules('Conduite 2026'), {PasswordRule.special}, reason: 'une espace n’est pas spéciale');
    expect(brokenPasswordRules('Aé#1${'é' * 35}'), {PasswordRule.maxBytes});
  });

  testWidgets('inscription puis activation préremplie', (tester) async {
    final f = await open(tester);
    await choose(tester, 'A – Moto');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);

    expect(f.paths, ['register']);
    expect(f.lastBody, {
      'identifier': '0612345678',
      'password': 'Conduite#2026',
      'firstName': 'Salma',
      'lastName': 'Berrada',
      'licenseCategory': 'A',
    });
    expect(find.byType(RegisterPage), findsNothing);
    final next = tester.widget<ActivationPage>(find.byType(ActivationPage));
    expect((next.identifier, next.password, next.codeSent), ('0612345678', 'Conduite#2026', true));
  });

  testWidgets('règles cochées pendant la saisie ; mot de passe faible refusé sans appel', (tester) async {
    final f = await open(tester);
    await tester.enterText(field('Mot de passe'), 'conduite1');
    await tester.pump();
    expect(find.byKey(const Key('rule-length-ok')), findsOneWidget);
    expect(find.byKey(const Key('rule-digit-ok')), findsOneWidget);
    expect(find.byKey(const Key('rule-uppercase-missing')), findsOneWidget);
    expect(find.byKey(const Key('rule-special-missing')), findsOneWidget);
    expect(find.byKey(const Key('rule-maxBytes-ok')), findsNothing);

    await choose(tester, 'A – Moto');
    await submit(tester);
    expect(find.textContaining('Mot de passe trop faible'), findsOneWidget);
    expect(f.requests, isEmpty);
  });

  testWidgets('email ou téléphone : un seul champ, son clavier, son contrôle ; saisies gardées', (tester) async {
    final f = await open(tester);
    await choose(tester, 'A – Moto');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    TextInputType? keyboard(String label) =>
        tester.widget<EditableText>(find.descendant(of: field(label), matching: find.byType(EditableText))).keyboardType;
    expect(keyboard('Téléphone'), TextInputType.phone);
    expect(field('Email'), findsNothing);

    await tester.enterText(field('Téléphone'), '+33612345678');
    await submit(tester);
    expect(find.textContaining('Numéro marocain attendu'), findsOneWidget);

    await chooseContact(tester, 'Email');
    expect(field('Téléphone'), findsNothing);
    expect(find.textContaining('Numéro marocain attendu'), findsNothing);
    expect(keyboard('Email'), TextInputType.emailAddress);
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsOneWidget);
    await tester.enterText(field('Email'), 'anas@gmail');
    await submit(tester);
    expect(find.text('Adresse email invalide (exemple : prenom.nom@exemple.com).'), findsOneWidget);
    expect(f.requests, isEmpty);

    await chooseContact(tester, 'Téléphone');
    expect(find.text('+33612345678'), findsOneWidget);
    await chooseContact(tester, 'Email');
    await tester.enterText(field('Email'), 'anas.b@gmail.com');
    await submit(tester);
    expect(f.lastBody['identifier'], 'anas.b@gmail.com');
  });

  testWidgets('prénom et nom : erreur sous chaque champ, espaces en trop retirés', (tester) async {
    final f = await open(tester);
    await choose(tester, 'A – Moto');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await tester.enterText(field('Prénom'), 'Anas2');
    await tester.enterText(field('Nom'), '@@');
    await submit(tester);
    expect(find.descendant(of: field('Prénom'), matching: find.text('Prénom invalide : lettres uniquement.')), findsOneWidget);
    expect(find.descendant(of: field('Nom'), matching: find.text('Nom invalide : lettres uniquement.')), findsOneWidget);
    expect(f.requests, isEmpty);
    await tester.enterText(field('Prénom'), ' محمد ');
    await tester.enterText(field('Nom'), 'Aït-Ben   Haddou');
    await submit(tester);
    expect((f.lastBody['firstName'], f.lastBody['lastName']), ('محمد', 'Aït-Ben Haddou'));
  });

  for (final (apiField, label, message) in [
    ('firstName', 'Prénom', 'Prénom invalide : lettres uniquement.'),
    ('lastName', 'Nom', 'Nom invalide : lettres uniquement.'),
  ]) {
    testWidgets('INVALID_NAME du serveur sur $apiField : message sous ce champ seulement', (tester) async {
      final f = await open(tester);
      f.replies['register'] = (_) => jsonResponse(400, {
            'code': 'INVALID_NAME',
            'message': 'refus serveur',
            'fields': {apiField: 'refus serveur'},
          });
      await choose(tester, 'A – Moto');
      await tester.enterText(field('Mot de passe'), 'Conduite#2026');
      await submit(tester);
      expect(find.descendant(of: field(label), matching: find.text(message)), findsOneWidget);
      expect(find.textContaining('lettres uniquement'), findsOneWidget);
      expect(find.byKey(const Key('auth-error')), findsNothing);
      expect(find.text('refus serveur'), findsNothing);
    });
  }

  testWidgets('catégories du serveur : choix obligatoire, libellé du serveur sans traduction', (tester) async {
    final f = await open(tester);
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsOneWidget);
    expect(f.requests, isEmpty);
    await choose(tester, 'E – Remorque');
    await submit(tester);
    expect(f.lastBody['licenseCategory'], 'E');
  });

  testWidgets('catégories indisponibles : rien n’est envoyé, nouvel essai possible', (tester) async {
    final f = AuthFixture();
    final working = f.categories;
    f.categories = () => apiError(503, 'UNAVAILABLE');
    await open(tester, fixture: f);
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);
    expect(f.requests, isEmpty);
    f.categories = working;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('register-category')), findsOneWidget);
  });

  testWidgets('refus du serveur traduit, saisie conservée', (tester) async {
    final f = await open(tester);
    f.replies['register'] = (_) => apiError(400, 'UNKNOWN_CATEGORY', 'refus serveur');
    await choose(tester, 'A – Moto');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);
    expect(find.text('Catégorie de permis non proposée.'), findsOneWidget);
    expect(find.text('Salma'), findsOneWidget);
  });
}
