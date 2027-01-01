import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/license_categories.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show fixture, tall;

void main() {
  Future<void> open(WidgetTester tester, M1Fixture f, String path, {Locale locale = const Locale('fr')}) async {
    tall(tester);
    await tester.pumpWidget(f.app(path, locale: locale));
    await tester.pumpAndSettle();
  }

  for (final role in [UserRole.secretary, UserRole.admin]) {
    testWidgets('${role.name} : Modifier depuis la fiche, enregistrer, fiche et liste à jour', (tester) async {
      final f = fixture(role);
      await open(tester, f, '/admin/students');
      await tester.tap(find.text('Salma Berrada'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Modifier'));
      await tester.pumpAndSettle();
      expect(find.text('Modifier l’élève'), findsOneWidget);

      await tester.enterText(field('Prénom'), 'Selma');
      await tester.enterText(field('Email'), '');
      await tester.enterText(field('Téléphone'), '0611223344');
      await tester.tap(find.byKey(const Key('student-category')));
      await tester.pumpAndSettle();
      await tester.tap(find.text('C – Poids lourd').last);
      await tester.pumpAndSettle();
      await submit(tester);

      final (version, changes) = f.accounts.studentUpdates.single;
      expect(version, 1, reason: 'expectedVersion lue à l’ouverture');
      expect((changes.firstName, changes.lastName), ('Selma', 'Berrada'));
      expect((changes.email, changes.phone), (null, '0611223344'));
      expect((changes.licenseCategory, changes.studentStatus), ('C', StudentStatus.active));
      expect(find.text('Modifications enregistrées.'), findsOneWidget);
      expect(find.text('Fiche élève'), findsOneWidget);
      expect(find.text('Selma Berrada'), findsOneWidget);

      await tester.tap(find.byType(BackButton));
      await tester.pumpAndSettle();
      expect(find.text('Selma Berrada'), findsOneWidget, reason: 'liste rechargée');
    });
  }

  testWidgets('validateurs partagés sous chaque champ, puis contact obligatoire', (tester) async {
    final f = fixture(UserRole.secretary);
    await open(tester, f, '/admin/students/s-1/edit');
    await tester.enterText(field('Prénom'), 'Salma2');
    await tester.enterText(field('Nom'), '');
    await tester.enterText(field('Email'), 'salma@exemple');
    await tester.enterText(field('Téléphone'), '0812345678');
    await submit(tester);
    expect(find.textContaining('2 à 50 lettres'), findsOneWidget);
    expect(find.text('Champ obligatoire.'), findsOneWidget);
    expect(find.textContaining('Adresse email invalide'), findsOneWidget);
    expect(find.textContaining('Numéro marocain attendu'), findsOneWidget);

    await tester.enterText(field('Prénom'), 'Salma');
    await tester.enterText(field('Nom'), 'Berrada');
    await tester.enterText(field('Email'), '');
    await tester.enterText(field('Téléphone'), '');
    await submit(tester);
    expect(find.text('Email ou téléphone obligatoire.'), findsOneWidget);
    expect(f.accounts.studentUpdates, isEmpty);
  });

  testWidgets('catégories proposées par l’école, celle de l’élève gardée même retirée', (tester) async {
    final f = fixture(UserRole.secretary)..auth.offered = const [LicenseCategory(code: 'A', label: 'Moto')];
    await open(tester, f, '/admin/students/s-1/edit');
    await tester.tap(find.byKey(const Key('student-category')));
    await tester.pumpAndSettle();
    expect(find.text('A – Moto'), findsWidgets);
    expect(find.text('B – Voiture'), findsWidgets);
    expect(find.text('C – Poids lourd'), findsNothing);
  });

  testWidgets('version périmée : message, puis rechargement de la nouvelle version', (tester) async {
    final f = fixture(UserRole.secretary);
    await open(tester, f, '/admin/students/s-1/edit');
    // Un collègue enregistre entre-temps.
    final other = student('s-1', 'Sara', 'Berrada');
    await f.dependencies.updateStudent(other, studentChanges(other));
    await submit(tester);
    expect(find.text('Modifié entre-temps : rechargez puis recommencez.'), findsOneWidget);

    await tester.tap(find.text('Recharger'));
    await tester.pumpAndSettle();
    expect(find.widgetWithText(TextFormField, 'Sara'), findsOneWidget);
    await submit(tester);
    expect(f.accounts.studentUpdates.last.$1, 2);
  });

  testWidgets('contact déjà utilisé : refus traduit, pas le détail du serveur', (tester) async {
    final f = fixture(UserRole.secretary)
      ..accounts.nextFailure = const DomainFailure(
          code: 'CONTACT_ALREADY_USED', message: 'serveur', statusCode: 409, fields: {'email': 'serveur'});
    await open(tester, f, '/admin/students/s-1/edit', locale: const Locale('en'));
    await submit(tester);
    expect(find.text('An account already exists with this email or phone number.'), findsOneWidget);
    expect(find.text('serveur'), findsNothing);
  });
}
