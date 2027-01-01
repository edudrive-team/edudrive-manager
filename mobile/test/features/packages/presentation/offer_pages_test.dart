import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';
import 'student_package_page_test.dart' show tall;

void main() {
  M1Fixture fixture() => M1Fixture(role: UserRole.admin)
    ..packages.catalog = [
      offer('o-b', 'Formule 20 h'),
      offer('o-90', 'Remise à niveau', minutes: 90),
      offer('o-x', 'Ancienne formule', active: false),
    ];

  Future<void> open(WidgetTester tester, M1Fixture f, String path, {Locale locale = const Locale('fr')}) async {
    tall(tester);
    await tester.pumpWidget(f.app(path, locale: locale));
    await tester.pumpAndSettle();
  }

  Future<void> choose(WidgetTester tester, String category) async {
    await tester.tap(find.byKey(const Key('offer-category')));
    await tester.pumpAndSettle();
    await tester.tap(find.text(category).last);
    await tester.pumpAndSettle();
  }

  testWidgets('liste : durée, examens blancs, validité et offres retirées', (tester) async {
    await open(tester, fixture(), '/admin/offers');
    expect(find.text('Offres de forfaits'), findsOneWidget);
    expect(find.text('Permis B · 20 h · examens blancs : 2 · 180 j'), findsNWidgets(2));
    expect(find.text('Permis B · 1 h 30 · examens blancs : 2 · 180 j'), findsOneWidget);
    expect(find.text('Retirée'), findsOneWidget);
  });

  testWidgets('catalogue vide', (tester) async {
    final f = M1Fixture(role: UserRole.admin);
    await open(tester, f, '/admin/offers');
    expect(find.text('Aucune offre au catalogue.'), findsOneWidget);
  });

  testWidgets('création : champs obligatoires, puis envoi en minutes et retour à la liste', (tester) async {
    final f = fixture();
    await open(tester, f, '/admin/offers');
    await tester.tap(find.text('Ajouter une offre'));
    await tester.pumpAndSettle();
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsNWidgets(2), reason: 'nom et catégorie');
    expect(find.text('Nombre entre 0 et 1000.'), findsOneWidget);
    expect(f.packages.savedOffers, isEmpty);

    await tester.enterText(field('Nom de l’offre'), ' Formule moto ');
    await choose(tester, 'A – Moto');
    await tester.enterText(field('Heures de conduite'), '15');
    await tester.enterText(field('Examens blancs'), '3');
    await tester.enterText(field('Validité (jours)'), '120');
    await submit(tester);

    final (id, draft) = f.packages.savedOffers.single;
    expect((id, draft.name, draft.licenseCategory, draft.active), (null, 'Formule moto', 'A', true));
    expect((draft.drivingMinutes, draft.mockExams, draft.validityDays), (900, 3, 120));
    expect(find.text('Offre créée.'), findsOneWidget);
    expect(find.text('Formule moto'), findsOneWidget, reason: 'liste rechargée');
  });

  testWidgets('bornes du serveur : durée totale, examens blancs et validité', (tester) async {
    final f = fixture();
    await open(tester, f, '/admin/offers/o-b');
    await tester.enterText(field('Heures de conduite'), '0');
    await tester.enterText(field('Minutes'), '29');
    await tester.enterText(field('Examens blancs'), '101');
    await tester.enterText(field('Validité (jours)'), '0');
    await submit(tester);
    expect(find.text('Durée totale entre 30 min et 1000 h.'), findsOneWidget);
    expect(find.text('Nombre entre 0 et 100.'), findsOneWidget);
    expect(find.text('Nombre entre 1 et 1095.'), findsOneWidget);

    await tester.enterText(field('Heures de conduite'), '1000');
    await tester.enterText(field('Minutes'), '1');
    await submit(tester);
    expect(find.text('Durée totale entre 30 min et 1000 h.'), findsOneWidget);
    expect(f.packages.savedOffers, isEmpty);
  });

  testWidgets('modification : les minutes sont gardées, l’offre peut être retirée', (tester) async {
    final f = fixture();
    await open(tester, f, '/admin/offers');
    await tester.tap(find.text('Remise à niveau'));
    await tester.pumpAndSettle();
    await tester.enterText(field('Validité (jours)'), '60');
    await tester.tap(find.byType(SwitchListTile));
    await submit(tester);

    final (id, draft) = f.packages.savedOffers.single;
    expect((id, draft.drivingMinutes, draft.mockExams, draft.validityDays), ('o-90', 90, 2, 60));
    expect(draft.active, isFalse);
    expect(find.text('Modifications enregistrées.'), findsOneWidget);
    expect(find.text('Retirée'), findsNWidgets(2));
  });

  for (final (locale, message) in [
    ('fr', 'Un forfait actif de cette catégorie porte déjà ce nom.'),
    ('en', 'An active package of this category already has this name.'),
    ('ar', 'توجد باقة نشطة من هذا الصنف بالاسم نفسه.'),
  ]) {
    testWidgets('OFFER_NAME_TAKEN traduit ($locale), saisie conservée', (tester) async {
      final f = fixture();
      await open(tester, f, '/admin/offers/o-90', locale: Locale(locale));
      await tester.enterText(find.widgetWithText(TextFormField, 'Remise à niveau'), 'formule 20 H');
      await submit(tester);
      expect(find.text(message), findsOneWidget);
      expect(find.text('message du serveur'), findsNothing);
      expect(find.widgetWithText(TextFormField, 'formule 20 H'), findsOneWidget);
      expect(f.packages.savedOffers, isEmpty);
    });
  }

  testWidgets('offre inconnue : message traduit', (tester) async {
    await open(tester, fixture(), '/admin/offers/inconnue', locale: const Locale('en'));
    expect(find.text('Offer not found.'), findsOneWidget);
  });
}
