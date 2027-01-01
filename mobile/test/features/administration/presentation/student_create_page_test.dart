import 'dart:async';

import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

Finder field(String label) => find.widgetWithText(TextFormField, label);

/// Formulaire entier à l'écran.
void tall(WidgetTester tester) {
  tester.view.physicalSize = const Size(900, 2400);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
}

Future<void> fill(WidgetTester tester, {String email = 'nadia@exemple.ma', String password = 'Guichet#2026'}) async {
  await tester.enterText(field('Prénom'), 'Nadia');
  await tester.enterText(field('Nom'), 'Bennani');
  await tester.enterText(field('Email'), email);
  await tester.enterText(field('Mot de passe initial'), password);
  await tester.tap(find.byKey(const Key('student-category')));
  await tester.pumpAndSettle();
  await tester.tap(find.text('B – Voiture').last);
  await tester.pumpAndSettle();
}

Future<void> send(WidgetTester tester) async {
  await tester.tap(find.text('Inscrire l’élève'));
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('depuis la liste, la secrétaire inscrit un élève avec référent puis arrive sur sa fiche',
      (tester) async {
    final f = M1Fixture(role: UserRole.secretary)..accounts.staff = [instructor('i-1', 'Karim', 'Idrissi')];
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Inscrire un élève'));
    await tester.pumpAndSettle();
    expect(find.text('Nouvel élève'), findsOneWidget);

    await fill(tester);
    await tester.tap(find.text('Aucun pour l’instant'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Karim Idrissi').last);
    await tester.pumpAndSettle();
    await send(tester);

    final sent = f.accounts.created.single;
    expect(sent.firstName, 'Nadia');
    expect(sent.licenseCategory, 'B');
    expect(sent.phone, isNull);
    expect(sent.referentInstructorId, 'i-1');
    expect(find.text('Fiche élève'), findsOneWidget);
    expect(find.text('Nadia Bennani'), findsOneWidget);
    expect(find.text('Référent : Karim Idrissi'), findsOneWidget);
  });

  testWidgets('sans email ni téléphone, ou mot de passe faible : refus du domaine, rien envoyé', (tester) async {
    final f = M1Fixture(role: UserRole.admin);
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();

    await fill(tester, email: '');
    await send(tester);
    expect(find.text('Email ou téléphone obligatoire.'), findsNWidgets(2));

    await tester.enterText(field('Email'), 'nadia@exemple.ma');
    await tester.enterText(field('Mot de passe initial'), 'faible');
    await send(tester);
    expect(find.textContaining('Mot de passe trop faible : 8 caractères minimum'), findsOneWidget);
    expect(f.accounts.created, isEmpty);
  });

  testWidgets('compte déjà existant : message clair, formulaire conservé', (tester) async {
    final f = M1Fixture(role: UserRole.secretary)
      ..accounts.onCreate = (_) async =>
          throw const DomainFailure(code: 'ACCOUNT_EXISTS', message: 'Déjà inscrit.', statusCode: 409);
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();
    await fill(tester);
    await send(tester);
    expect(find.text('Un compte existe déjà avec cet email ou ce téléphone.'), findsOneWidget);
    expect(find.text('Nouvel élève'), findsOneWidget);
  });

  testWidgets('petit écran : les champs hors de la vue sont contrôlés aussi', (tester) async {
    final f = M1Fixture(role: UserRole.secretary);
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();
    await fill(tester);
    await tester.enterText(field('Prénom'), 'Nadia2');
    await tester.enterText(field('Téléphone'), '+33612345678');
    tester.view.physicalSize = const Size(900, 500);
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.text('Inscrire l’élève'));
    await tester.pumpAndSettle();
    await send(tester);
    expect(f.accounts.created, isEmpty);
    expect(find.textContaining('2 à 50 lettres'), findsOneWidget);
    expect(find.textContaining('Numéro marocain attendu'), findsOneWidget);
  });

  testWidgets('refus du serveur sur un champ : message traduit sous ce champ', (tester) async {
    final f = M1Fixture(role: UserRole.secretary)
      ..accounts.onCreate = (_) async => throw const DomainFailure(
          code: 'INVALID_NAME', message: 'refus serveur', statusCode: 400, fields: {'lastName': 'refus serveur'});
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();
    await fill(tester);
    await send(tester);
    expect(find.descendant(of: field('Nom'), matching: find.textContaining('2 à 50 lettres')), findsOneWidget);
    expect(find.text('refus serveur'), findsNothing);
  });

  testWidgets('référents : seulement les moniteurs de la catégorie choisie', (tester) async {
    final f = M1Fixture(role: UserRole.secretary)..accounts.staff = [instructor('i-1', 'Karim', 'Idrissi')];
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('student-category')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('A – Moto').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Aucun pour l’instant'));
    await tester.pumpAndSettle();
    expect(find.text('Karim Idrissi'), findsNothing, reason: 'enseigne B');
  });

  testWidgets('double appui pendant l’envoi : une seule inscription', (tester) async {
    final gate = Completer<StudentAccount>();
    final f = M1Fixture(role: UserRole.secretary)..accounts.onCreate = (_) => gate.future;
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();
    await fill(tester);
    await tester.tap(find.text('Inscrire l’élève'));
    await tester.pump();
    await tester.tap(find.text('Inscrire l’élève'), warnIfMissed: false);
    await tester.pump();
    expect(f.accounts.created, hasLength(1));
    gate.complete(student('s-9', 'Nadia', 'Bennani'));
    await tester.pumpAndSettle();
  });

  testWidgets('réservé au secrétariat et à l’admin', (tester) async {
    final f = M1Fixture(role: UserRole.instructor);
    tall(tester);
    await tester.pumpWidget(f.app('/admin/students/new'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
  });
}
