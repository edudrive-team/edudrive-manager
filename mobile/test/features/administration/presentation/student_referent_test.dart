import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show submit;
import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show fixture, tall;

void main() {
  /// Karim (B) est le référent de Salma (B) ; Nadia enseigne A et B, Omar C, Hind (B) est désactivée.
  M1Fixture school(UserRole role) => fixture(role)
    ..accounts.staff = [
      instructor('i-1', 'Karim', 'Idrissi'),
      staffMemberOf('i-2', 'Nadia', 'Fassi', categories: ['A', 'B']),
      staffMemberOf('i-3', 'Omar', 'Tazi', categories: ['C']),
      staffMemberOf('i-4', 'Hind', 'Alami', categories: ['B'], status: AccountStatus.disabled),
      staffMemberOf('i-5', 'Sara', 'Bureau', role: UserRole.secretary),
    ];

  Future<void> open(WidgetTester tester, M1Fixture f, {Locale locale = const Locale('fr')}) async {
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/s-1', locale: locale));
    await tester.pumpAndSettle();
  }

  Future<void> openDialog(WidgetTester tester) async {
    await tester.tap(find.text('Changer de moniteur référent'));
    await tester.pumpAndSettle();
  }

  Future<void> choose(WidgetTester tester, String name) async {
    await tester.tap(find.byKey(const Key('referent')));
    await tester.pumpAndSettle();
    await tester.tap(find.text(name).last);
    await tester.pumpAndSettle();
  }

  Finder save() => find.widgetWithText(FilledButton, 'Enregistrer');

  for (final role in [UserRole.secretary, UserRole.admin]) {
    testWidgets('${role.name} : seuls les moniteurs actifs de la catégorie sont proposés', (tester) async {
      final f = school(role);
      await open(tester, f);
      expect(find.byKey(const Key('referent-warning')), findsNothing);
      await openDialog(tester);
      expect(tester.widget<FilledButton>(save()).onPressed, isNull, reason: 'rien n’a changé');

      await tester.tap(find.byKey(const Key('referent')));
      await tester.pumpAndSettle();
      for (final absent in ['Omar Tazi', 'Hind Alami', 'Sara Bureau']) {
        expect(find.text(absent), findsNothing);
      }
      await tester.tap(find.text('Nadia Fassi').last);
      await tester.pumpAndSettle();
      await tester.tap(save());
      await tester.pumpAndSettle();
      expect(f.accounts.referents, [('s-1', 'i-2')]);
      expect(find.text('Moniteur référent enregistré.'), findsOneWidget);
      expect(find.text('Référent : Nadia Fassi'), findsOneWidget);
    });
  }

  testWidgets('référent retiré', (tester) async {
    final f = school(UserRole.secretary);
    await open(tester, f);
    await openDialog(tester);
    await choose(tester, 'Aucun moniteur référent');
    await tester.tap(save());
    await tester.pumpAndSettle();
    expect(f.accounts.referents, [('s-1', null)]);
    expect(find.text('Aucun moniteur référent'), findsOneWidget);
  });

  testWidgets('catégorie changée : avertissement, puis choix d’un référent habilité', (tester) async {
    final f = school(UserRole.secretary);
    await open(tester, f);
    await tester.tap(find.text('Modifier'));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('student-category')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('C – Poids lourd').last);
    await tester.pumpAndSettle();
    await submit(tester);
    expect(find.text('Karim Idrissi n’enseigne pas la catégorie C : choisissez un autre moniteur référent.'),
        findsOneWidget);

    await openDialog(tester);
    expect(find.text('Karim Idrissi'), findsNothing, reason: 'plus proposé, aucune présélection');
    expect(tester.widget<FilledButton>(save()).onPressed, isNull);
    await choose(tester, 'Omar Tazi');
    await tester.tap(save());
    await tester.pumpAndSettle();
    expect(f.accounts.referents, [('s-1', 'i-3')]);
    expect(find.byKey(const Key('referent-warning')), findsNothing);
  });

  testWidgets('aucun moniteur pour la catégorie', (tester) async {
    final f = school(UserRole.secretary)..accounts.staff = [staffMemberOf('i-3', 'Omar', 'Tazi', categories: ['C'])];
    await open(tester, f);
    await openDialog(tester);
    expect(find.text('Aucun moniteur actif n’enseigne la catégorie B.'), findsOneWidget);
  });

  testWidgets('refus du serveur traduit, la fenêtre reste ouverte', (tester) async {
    final f = school(UserRole.secretary);
    await open(tester, f);
    await openDialog(tester);
    await choose(tester, 'Nadia Fassi');
    f.accounts.nextFailure = const DomainFailure(code: 'INVALID_REFERENT', message: 'serveur', statusCode: 400);
    await tester.tap(save());
    await tester.pumpAndSettle();
    expect(find.text('Le référent doit être un moniteur actif qui enseigne cette catégorie.'), findsOneWidget);
    await tester.tap(save());
    await tester.pumpAndSettle();
    expect(f.accounts.referents, [('s-1', 'i-2')]);
  });

  for (final (locale, button) in [('en', 'Change referent instructor'), ('ar', 'تغيير المدرّب المرجعي')]) {
    testWidgets('traduit ($locale)', (tester) async {
      await open(tester, school(UserRole.admin), locale: Locale(locale));
      expect(find.text(button), findsOneWidget);
    });
  }
}
