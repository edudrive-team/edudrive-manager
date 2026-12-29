import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/activation_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/register_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

void main() {
  Future<AuthFixture> open(WidgetTester tester) async {
    final f = AuthFixture();
    await f.open(
      tester,
      RegisterPage(registerStudent: RegisterStudent(f.repository), activateAccount: ActivateAccount(f.repository)),
    );
    await tester.enterText(field('Prénom'), 'Salma');
    await tester.enterText(field('Nom'), 'Berrada');
    await tester.enterText(field('Email ou téléphone'), ' 0612345678 ');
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
    await tester.enterText(field('Catégorie de permis'), 'a');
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

    await submit(tester);
    expect(find.textContaining('Mot de passe trop faible'), findsOneWidget);
    expect(f.server.requests, isEmpty);
  });

  testWidgets('refus du serveur traduit, saisie conservée', (tester) async {
    final f = await open(tester);
    f.replies['register'] = (_) => apiError(400, 'UNKNOWN_CATEGORY', 'refus serveur');
    await tester.enterText(field('Mot de passe'), 'Conduite#2026');
    await submit(tester);
    expect(find.text('Catégorie de permis non proposée.'), findsOneWidget);
    expect(find.text('Salma'), findsOneWidget);
  });
}
