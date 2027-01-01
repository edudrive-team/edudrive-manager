import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/presentation/widgets/m1_widgets.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

void tall(WidgetTester tester) {
  tester.view.physicalSize = const Size(1000, 2400);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
}

M1Fixture fixture({List<StudentPackage> packages = const [], UserRole role = UserRole.secretary}) {
  final f = M1Fixture(role: role)..accounts.students = [student('s-1', 'Salma', 'Berrada')];
  f.packages
    ..byStudent['s-1'] = packages
    ..catalog = [
      offer('o-c', 'Poids lourd', category: 'C'),
      offer('o-b', 'Formule 20 h'),
      offer('o-x', 'Ancienne formule', active: false),
    ];
  return f;
}

Future<void> openAdjust(WidgetTester tester) async {
  await tester.tap(find.text('Ajuster le solde'));
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('élève sans forfait : depuis la fiche, la secrétaire attribue une offre active', (tester) async {
    tall(tester);
    final f = fixture();
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Forfait'));
    await tester.pumpAndSettle();

    expect(find.text('Aucun forfait attribué à cet élève.'), findsOneWidget);
    expect(find.text('Ajuster le solde'), findsNothing);
    await tester.tap(find.text('Attribuer un forfait'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Attribuer'));
    await tester.pumpAndSettle();
    expect(find.text('Choisissez une offre.'), findsOneWidget);

    await tester.tap(find.byType(DropdownButtonFormField<String>));
    await tester.pumpAndSettle();
    expect(find.textContaining('Ancienne formule'), findsNothing, reason: 'offres inactives exclues');
    await tester.tap(find.textContaining('Formule 20 h').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Attribuer'));
    await tester.pumpAndSettle();

    expect(f.packages.assignments.single.$2, 'o-b');
    expect(find.text('Forfait attribué.'), findsOneWidget);
    expect(find.text('Attribuer un forfait'), findsNothing, reason: 'un seul forfait actif');
    expect(find.text('Ajuster le solde'), findsOneWidget);
  });

  testWidgets('ajustement motivé : motif obligatoire, puis crédit enregistré', (tester) async {
    tall(tester);
    final f = fixture(packages: [package(alerts: {PackageAlert.lowBalance})]);
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Solde faible : 1 h 30 disponibles'), findsOneWidget);

    await openAdjust(tester);
    await tester.enterText(find.widgetWithText(TextFormField, 'Minutes'), '60');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();
    expect(find.text('Motif obligatoire (3 caractères minimum).'), findsOneWidget);
    expect(f.packages.adjustments, isEmpty);

    await tester.enterText(find.widgetWithText(TextFormField, 'Motif (tracé dans le journal d’audit)'), 'Leçon offerte');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();
    expect(f.packages.adjustments.single.minutes, 60);
    expect(f.packages.adjustments.single.reason, 'Leçon offerte');
    expect(find.text('Ajustement enregistré.'), findsOneWidget);
    expect(tester.widget<Text>(find.byKey(const Key('available-minutes'))).data, '2 h 30');
  });

  testWidgets('ajustement : bornes des minutes, retrait limité au disponible, motif de 255 caractères', (tester) async {
    tall(tester);
    final f = fixture(packages: [package()]);
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();
    await openAdjust(tester);
    final minutes = find.widgetWithText(TextFormField, 'Minutes');
    final reason = find.widgetWithText(TextFormField, 'Motif (tracé dans le journal d’audit)');
    await tester.enterText(reason, 'x' * 300);
    expect(tester.widget<TextFormField>(reason).controller!.text, hasLength(255));

    Future<void> refused(String value, Finder message) async {
      await tester.enterText(minutes, value);
      await tester.tap(find.text('Enregistrer'));
      await tester.pumpAndSettle();
      expect(message, findsOneWidget, reason: value);
    }

    await refused('0', find.text('Nombre de minutes positif.'));
    await refused('60001', find.text('Nombre entre 1 et 60000.'));
    await tester.tap(find.text('Retirer'));
    await refused('50000', find.textContaining('Retrait impossible'));
    expect(f.packages.adjustments, isEmpty);
  });

  testWidgets('attribution : seules les offres de la catégorie de l’élève', (tester) async {
    tall(tester);
    await tester.pumpWidget(fixture().app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Attribuer un forfait'));
    await tester.pumpAndSettle();
    await tester.tap(find.byType(DropdownButtonFormField<String>));
    await tester.pumpAndSettle();
    expect(find.textContaining('Formule 20 h'), findsWidgets);
    expect(find.textContaining('Poids lourd'), findsNothing);
  });

  testWidgets('réseau coupé : le nouvel essai reprend la même clé ; une autre saisie en prend une nouvelle',
      (tester) async {
    tall(tester);
    final f = fixture(packages: [package()]);
    f.packages.nextAdjustFailure = networkDown;
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();

    await openAdjust(tester);
    await tester.tap(find.text('Retirer'));
    await tester.enterText(find.widgetWithText(TextFormField, 'Minutes'), '30');
    await tester.enterText(find.widgetWithText(TextFormField, 'Motif (tracé dans le journal d’audit)'), 'Erreur de saisie');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();
    expect(find.text('Connexion impossible. Vérifiez le réseau.'), findsOneWidget);

    f.packages.nextAdjustFailure = networkDown;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    final keys = f.packages.adjustments.map((a) => a.key).toList();
    expect(keys, hasLength(2));
    expect(keys[1], keys[0]);
    expect(f.packages.adjustments.first.minutes, -30);

    await tester.enterText(find.widgetWithText(TextFormField, 'Minutes'), '45');
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(f.packages.adjustments.last.key, isNot(keys[0]), reason: 'nouvelle saisie, nouvel ajustement');
    expect(find.text('Ajustement enregistré.'), findsOneWidget);
  });

  testWidgets('prolongation : motif obligatoire, nouvelle date après l’expiration actuelle', (tester) async {
    tall(tester);
    final f = fixture(packages: [package(alerts: {PackageAlert.expiringSoon})]);
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Prolonger'));
    await tester.pumpAndSettle();
    expect(find.text('Expiration actuelle : 01/03/2027'), findsOneWidget);
    await tester.tap(find.widgetWithText(FilledButton, 'Prolonger'));
    await tester.pumpAndSettle();
    expect(find.text('Motif obligatoire (3 caractères minimum).'), findsOneWidget);
    expect(f.packages.extensions, isEmpty);

    final shown = tester.widget<Text>(find.byKey(const Key('new-expiry'))).data!;
    await tester.enterText(find.widgetWithText(TextFormField, 'Motif (tracé dans le journal d’audit)'), 'Arrêt maladie');
    await tester.tap(find.widgetWithText(FilledButton, 'Prolonger'));
    await tester.pumpAndSettle();

    final (packageId, date, reason) = f.packages.extensions.single;
    expect(packageId, 'p-1');
    expect(reason, 'Arrêt maladie');
    expect(date.isAfter(DateTime(2027, 3, 1)), isTrue);
    expect(shown, 'Nouvelle expiration : ${formatDate(date)}');
    expect(find.text('Forfait prolongé.'), findsOneWidget);
    expect(find.text('Expire le ${formatDate(date)}'), findsOneWidget);
    expect(find.textContaining('Expiration proche'), findsNothing);
  });

  testWidgets('pas de prolongation sans forfait', (tester) async {
    final f = fixture();
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();
    expect(find.text('Prolonger'), findsNothing);
  });

  testWidgets('forfaits précédents listés sous le forfait en cours', (tester) async {
    tall(tester);
    final f = fixture(packages: [
      package(id: 'p-2'),
      package(id: 'p-1', status: PackageStatus.expired, expiresOn: DateTime(2026, 6, 1), alerts: {}),
    ]);
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();
    expect(find.text('Forfaits précédents'), findsOneWidget);
    expect(find.text('Expiré'), findsOneWidget);
  });

  testWidgets('l’élève ne peut pas ouvrir le forfait d’un élève côté secrétariat', (tester) async {
    final f = fixture(packages: [package()], role: UserRole.student);
    await tester.pumpWidget(f.app('/admin/students/s-1/package'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
  });
}
