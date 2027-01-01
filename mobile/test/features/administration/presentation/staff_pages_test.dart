import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show fixture, tall;

M1Fixture staffFixture() => M1Fixture(role: UserRole.admin)
  ..accounts.staff = [
    staffMemberOf('i-1', 'Karim', 'Idrissi', categories: ['B']),
    staffMemberOf('x-1', 'Nadia', 'Tazi', role: UserRole.secretary),
    staffMemberOf('u-1', 'Nora', 'Admin', role: UserRole.admin),
  ];

void main() {
  Future<void> open(WidgetTester tester, M1Fixture f, String path) async {
    tall(tester);
    await tester.pumpWidget(f.app(path));
    await tester.pumpAndSettle();
  }

  Future<void> confirm(WidgetTester tester, String button) async {
    await tester.tap(find.text(button));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('confirm-status')));
    await tester.pumpAndSettle();
  }

  testWidgets('liste filtrée par rôle', (tester) async {
    await open(tester, staffFixture(), '/admin/staff');
    expect(find.text('Karim Idrissi'), findsOneWidget);
    await tester.tap(find.widgetWithText(ChoiceChip, 'Secrétaire'));
    await tester.pumpAndSettle();
    expect(find.text('Karim Idrissi'), findsNothing);
    expect(find.text('Nadia Tazi'), findsOneWidget);
  });

  testWidgets('création d’un moniteur avec ses catégories, puis retour à la liste', (tester) async {
    final f = staffFixture();
    await open(tester, f, '/admin/staff');
    await tester.tap(find.text('Ajouter un membre'));
    await tester.pumpAndSettle();
    await submit(tester);
    expect(f.accounts.createdStaff, isEmpty, reason: 'champs obligatoires');

    await tester.enterText(field('Prénom'), 'Hicham');
    await tester.enterText(field('Nom'), 'Fassi');
    await tester.enterText(field('Email'), 'hicham@exemple.ma');
    await tester.tap(find.text('A – Moto'));
    await submit(tester);

    final created = f.accounts.createdStaff.single;
    expect((created.role, created.phone), (UserRole.instructor, null));
    expect(created.categories, {'A'});
    expect(find.text('Compte créé pour Hicham Fassi : invitation envoyée.'), findsOneWidget);
    expect(find.text('Hicham Fassi'), findsOneWidget);
  });

  testWidgets('personnel : nom, email et téléphone contrôlés sous chaque champ', (tester) async {
    final f = staffFixture();
    await open(tester, f, '/admin/staff/new');
    await tester.enterText(field('Prénom'), 'Hicham2');
    await tester.enterText(field('Nom'), 'F');
    await tester.enterText(field('Email'), 'hicham@exemple');
    await tester.enterText(field('Téléphone'), '0812345678');
    await submit(tester);
    expect(find.descendant(of: field('Prénom'), matching: find.text('Prénom invalide : lettres uniquement.')), findsOneWidget);
    expect(find.descendant(of: field('Nom'), matching: find.text('Nom invalide : lettres uniquement.')), findsOneWidget);
    expect(find.textContaining('Adresse email invalide'), findsOneWidget);
    expect(find.textContaining('Numéro marocain attendu'), findsOneWidget);
    expect(f.accounts.createdStaff, isEmpty);
  });

  for (final (apiField, label, message) in [
    ('firstName', 'Prénom', 'Prénom invalide : lettres uniquement.'),
    ('lastName', 'Nom', 'Nom invalide : lettres uniquement.'),
  ]) {
    testWidgets('INVALID_NAME du serveur sur $apiField : message sous ce champ seulement', (tester) async {
      final f = staffFixture();
      await open(tester, f, '/admin/staff/i-1');
      f.accounts.nextFailure = DomainFailure(
          code: 'INVALID_NAME', message: 'refus serveur', statusCode: 400, fields: {apiField: 'refus serveur'});
      await submit(tester);
      expect(find.descendant(of: field(label), matching: find.text(message)), findsOneWidget);
      expect(find.textContaining('lettres uniquement'), findsOneWidget);
      expect(find.byKey(const Key('auth-error')), findsNothing);
      expect(find.text('refus serveur'), findsNothing);
    });
  }

  testWidgets('une secrétaire n’a pas de catégories', (tester) async {
    await open(tester, staffFixture(), '/admin/staff/new');
    expect(find.text('Catégories enseignées'), findsOneWidget);
    await tester.tap(find.byKey(const Key('staff-role')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Secrétaire').last);
    await tester.pumpAndSettle();
    expect(find.text('Catégories enseignées'), findsNothing);
  });

  testWidgets('modification des coordonnées et des catégories, chacune avec sa version', (tester) async {
    final f = staffFixture();
    await open(tester, f, '/admin/staff/i-1');
    await tester.enterText(field('Téléphone'), '0611223344');
    await tester.tap(find.text('C – Poids lourd'));
    await submit(tester);
    final saved = f.accounts.staff.first;
    expect((saved.phone, saved.version), ('0611223344', 3));
    expect(saved.categories, ['B', 'C']);
    expect(find.text('Modifications enregistrées.'), findsOneWidget);
  });

  testWidgets('version périmée : message et rechargement', (tester) async {
    final f = staffFixture();
    await open(tester, f, '/admin/staff/i-1');
    f.accounts.nextFailure = stale;
    await submit(tester);
    expect(find.text('Modifié entre-temps : rechargez puis recommencez.'), findsOneWidget);
    expect(find.text('Recharger'), findsOneWidget);
  });

  testWidgets('désactiver puis réactiver un membre du personnel, après confirmation', (tester) async {
    final f = staffFixture();
    await open(tester, f, '/admin/staff/i-1');
    await tester.tap(find.text('Désactiver le compte'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Annuler'));
    await tester.pumpAndSettle();
    expect(f.accounts.statusChanges, isEmpty);

    await confirm(tester, 'Désactiver le compte');
    expect(find.textContaining('Compte désactivé'), findsWidgets);
    await confirm(tester, 'Activer le compte');
    expect(f.accounts.statusChanges, [('i-1', AccountStatus.disabled), ('i-1', AccountStatus.active)]);
  });

  testWidgets('pas de bouton sur son propre compte', (tester) async {
    await open(tester, staffFixture(), '/admin/staff/u-1');
    expect(find.text('Nora Admin'), findsOneWidget);
    expect(find.text('Désactiver le compte'), findsNothing);
  });

  testWidgets('fiche élève : statut du compte pour l’administrateur seulement', (tester) async {
    final f = fixture(UserRole.admin);
    await open(tester, f, '/admin/students/s-1');
    await confirm(tester, 'Désactiver le compte');
    expect(f.accounts.statusChanges, [('s-1', AccountStatus.disabled)]);

    await tester.pumpWidget(KeyedSubtree(
      key: UniqueKey(),
      child: fixture(UserRole.secretary).app('/admin/students/s-1'),
    ));
    await tester.pumpAndSettle();
    expect(find.text('Fiche élève'), findsOneWidget);
    expect(find.text('Désactiver le compte'), findsNothing);
  });
}
