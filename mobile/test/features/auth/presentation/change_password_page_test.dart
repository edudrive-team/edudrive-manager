import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';

void main() {
  const old = 'Conduite#2026', fresh = 'Nouveau#2027';

  Future<void> open(WidgetTester tester, M1Fixture f, {String path = '/profile/password', Locale locale = const Locale('fr')}) async {
    tester.view.physicalSize = const Size(1000, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(f.app(path, locale: locale));
    await tester.pumpAndSettle();
  }

  Future<void> fill(WidgetTester tester, String current, String password, String confirmation) async {
    await tester.enterText(find.byType(TextFormField).at(0), current);
    await tester.enterText(find.byType(TextFormField).at(1), password);
    await tester.enterText(find.byType(TextFormField).at(2), confirmation);
    await submit(tester);
  }

  for (final role in UserRole.values) {
    testWidgets('${role.name} : depuis le profil, mot de passe changé et session fermée', (tester) async {
      final f = M1Fixture(role: role);
      await open(tester, f, path: '/profile');
      await tester.tap(find.text('Changer le mot de passe'));
      await tester.pumpAndSettle();
      expect(find.textContaining('Toutes vos sessions seront fermées'), findsOneWidget);
      expect(field('Mot de passe actuel'), findsOneWidget);
      await fill(tester, old, fresh, fresh);
      expect(f.auth.passwordChanges, [(old, fresh)]);
      expect(f.auth.logouts, 1);
      expect(find.text('Mot de passe modifié. Connectez-vous.'), findsOneWidget);
    });
  }

  testWidgets('règles cochées pendant la saisie ; rien n’est envoyé tant que la saisie est refusée', (tester) async {
    final f = M1Fixture();
    await open(tester, f);
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsWidgets);

    await fill(tester, old, 'faible', 'faible');
    expect(find.byKey(const Key('rule-uppercase-missing')), findsOneWidget);
    await fill(tester, old, fresh, 'Nouveau#2028');
    expect(find.byKey(const Key('rule-uppercase-ok')), findsOneWidget);
    expect(find.text('Les deux mots de passe sont différents.'), findsOneWidget);
    expect(f.auth.passwordChanges, isEmpty);
  });

  for (final (code, status, locale, message) in [
    ('INVALID_PASSWORD', 400, 'fr', 'Mot de passe actuel incorrect.'),
    ('INVALID_PASSWORD', 400, 'en', 'The current password is incorrect.'),
    ('INVALID_PASSWORD', 400, 'ar', 'كلمة المرور الحالية غير صحيحة.'),
    ('TEMPORARILY_LOCKED', 429, 'fr', 'Trop d’échecs : réessayez plus tard.'),
    ('TEMPORARILY_LOCKED', 429, 'en', 'Too many failed attempts: try again later.'),
    ('TEMPORARILY_LOCKED', 429, 'ar', 'محاولات فاشلة كثيرة: حاول لاحقًا.'),
    ('NO_PASSWORD', 409, 'fr', 'Vous vous connectez avec Google : choisissez d’abord un mot de passe avec « Mot de passe oublié ? », depuis l’écran de connexion.'),
    ('SAME_PASSWORD', 400, 'fr', 'Le nouveau mot de passe doit être différent de l’actuel.'),
    ('SAME_PASSWORD', 400, 'ar', 'يجب أن تختلف كلمة المرور الجديدة عن الحالية.'),
    ('PASSWORD_CHANGED_ELSEWHERE', 409, 'fr', 'Le mot de passe vient d’être modifié ailleurs : reconnectez-vous.'),
  ]) {
    testWidgets('$code traduit ($locale), session gardée', (tester) async {
      final f = M1Fixture();
      await open(tester, f, locale: Locale(locale));
      f.auth.nextFailure = DomainFailure(
          code: code, message: 'serveur', statusCode: status, fields: const {'newPassword': 'serveur'});
      await fill(tester, old, fresh, fresh);
      expect(find.text(message), findsOneWidget);
      expect(f.auth.logouts, 0);
    });
  }
}
