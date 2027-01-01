import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/administration/presentation/widgets/meeting_points_editor.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show tall;

void main() {
  late M1Fixture f;

  Future<void> open(WidgetTester tester) async {
    tall(tester);
    f = M1Fixture(role: UserRole.admin);
    await tester.pumpWidget(f.app('/admin/settings'));
    await tester.pumpAndSettle();
  }

  Finder inDay(int day, Finder what) => find.descendant(of: find.byKey(ValueKey('day-$day')), matching: what);

  Future<void> addDefaultRange(WidgetTester tester, int day) async {
    await tester.tap(inDay(day, find.byIcon(Icons.add)));
    await tester.pumpAndSettle();
    for (var i = 0; i < 2; i++) {
      await tester.tap(find.text('OK'));
      await tester.pumpAndSettle();
    }
  }

  testWidgets('coordonnées, horaires, pièces et seuils envoyés avec la version lue', (tester) async {
    await open(tester);
    await tester.enterText(field('Nom de l’école'), 'Atlas Conduite');
    await tester.enterText(field('Adresse'), '');
    await tester.enterText(field('Solde faible à partir de (minutes)'), '90');
    await tester.tap(find.text('Certificat médical'));
    await tester.tap(inDay(1, find.byTooltip('Supprimer')).last);
    await tester.pumpAndSettle();
    await addDefaultRange(tester, 2);
    expect(inDay(2, find.text('08:00 – 12:00')), findsOneWidget);
    await submit(tester);

    final (changes, version) = f.settings.updates.single;
    expect(version, 4);
    expect((changes.name, changes.address, changes.lowBalanceMinutes), ('Atlas Conduite', null, 90));
    expect(changes.requiredDocuments, {DocumentType.nationalId, DocumentType.medicalCertificate});
    expect(changes.openingHours[1]!.map((r) => '${r.opens}-${r.closes}'), ['08:00-12:00']);
    expect(changes.openingHours[2], hasLength(1));
    expect(find.text('Modifications enregistrées.'), findsOneWidget);
  });

  testWidgets('plage qui chevauche une autre : refusée', (tester) async {
    await open(tester);
    await addDefaultRange(tester, 1);
    expect(find.textContaining('Plage refusée'), findsOneWidget);
    expect(inDay(1, find.byType(InputChip)), findsNWidgets(2));
  });

  testWidgets('seuil hors limites ou nom vide : aucun envoi', (tester) async {
    await open(tester);
    await tester.enterText(field('Nom de l’école'), ' ');
    await tester.enterText(field('Expiration proche à partir de (jours)'), '400');
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsOneWidget);
    expect(find.text('Nombre entre 0 et 365.'), findsOneWidget);
    expect(f.settings.updates, isEmpty);
  });

  testWidgets('lieux de rendez-vous et calendrier de relance', (tester) async {
    await open(tester);
    await tester.tap(find.text('Ajouter un lieu'));
    await tester.pumpAndSettle();
    await tester.enterText(field('Nom du lieu'), 'gare');
    await tester.enterText(field('Latitude, longitude'), '95, 0');
    await tester.tap(find.byKey(const Key('meeting-ok')));
    await tester.pumpAndSettle();
    expect(find.text('Un autre lieu porte ce nom.'), findsOneWidget);
    expect(find.text('Coordonnées invalides.'), findsOneWidget);
    await tester.enterText(field('Nom du lieu'), 'Port');
    await tester.enterText(field('Latitude, longitude'), '33.6, -7.62');
    await tester.tap(find.byKey(const Key('meeting-ok')));
    await tester.pumpAndSettle();

    await tester.enterText(field('Jours de relance des élèves'), '0, 0');
    await submit(tester);
    expect(find.text('5 jours différents au maximum, de 0 à 90.'), findsOneWidget);
    expect(f.settings.updates, isEmpty);
    await tester.enterText(field('Jours de relance des élèves'), '10, 0');
    await submit(tester);

    final changes = f.settings.updates.single.$1;
    expect(changes.reminderDays, [0, 10]);
    expect([for (final p in changes.meetingPoints) (p.id, p.name, p.latitude)], [('p-1', 'Gare', 33.59), (null, 'Port', 33.6)]);
  });

  testWidgets('catégories : enregistrées aussitôt, refus affiché', (tester) async {
    await open(tester);
    Finder toggle(String code) =>
        find.descendant(of: find.byKey(ValueKey('category-$code')), matching: find.byType(Switch));
    await tester.tap(toggle('E'));
    await tester.pumpAndSettle();
    expect(f.settings.categories.last.active, isTrue);
    expect(f.settings.updates, isEmpty);

    f.settings.nextFailure = const DomainFailure(code: 'LAST_LICENSE_CATEGORY', message: 'x', statusCode: 409);
    await tester.tap(toggle('B'));
    await tester.pumpAndSettle();
    expect(find.text('L’école doit proposer au moins une catégorie.'), findsOneWidget);
    expect(tester.widget<Switch>(toggle('B')).value, isTrue);
  });

  test('coordonnées collées depuis une carte', () {
    expect(parseCoordinates('33.5899, -7.5912'), (33.5899, -7.5912));
    expect(parseCoordinates('33.5 -7.5'), (33.5, -7.5));
    for (final bad in ['', '33.5', '91, 0', '0, 181', 'a, b']) {
      expect(parseCoordinates(bad), isNull, reason: bad);
    }
  });

  testWidgets('version périmée : proposition de recharger', (tester) async {
    await open(tester);
    f.settings.nextFailure = stale;
    await submit(tester);
    expect(find.text('Recharger'), findsOneWidget);
  });
}
