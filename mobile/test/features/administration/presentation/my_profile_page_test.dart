import 'dart:typed_data';

import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/document_files.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show tall;

void main() {
  Future<void> open(WidgetTester tester, M1Fixture f) async {
    tall(tester);
    await tester.pumpWidget(f.app('/profile'));
    await tester.pumpAndSettle();
  }

  Future<void> choose(WidgetTester tester, String category) async {
    await tester.tap(find.byKey(const Key('profile-category')));
    await tester.pumpAndSettle();
    await tester.tap(find.text(category).last);
    await tester.pumpAndSettle();
  }

  testWidgets('élève : nom et catégorie enregistrés ; nouveau téléphone en attente', (tester) async {
    final f = M1Fixture();
    await open(tester, f);
    expect(find.text('Mon profil'), findsOneWidget);
    expect(find.text('salma@exemple.ma'), findsOneWidget);
    expect(find.byKey(const Key('pending-contacts')), findsNothing);

    await tester.enterText(field('Prénom'), ' Salma  Zineb ');
    await tester.enterText(field('Téléphone'), '06 98 76 54 32');
    await tester.pump();
    await tester.enterText(field('Mot de passe actuel'), 'Secret123!');
    await choose(tester, 'A – Moto');
    await submit(tester);
    expect(f.auth.updates.single, (first: 'Salma Zineb', last: 'Berrada', email: 'salma@exemple.ma', phone: '06 98 76 54 32', category: 'A'));
    expect(find.text('Nouveau téléphone à confirmer'), findsOneWidget);
    expect(find.text('+212612345678'), findsOneWidget, reason: 'ancien numéro toujours utilisé');
    expect(find.text('Modifications enregistrées.'), findsOneWidget);

    // La version suivante est utilisée, et la catégorie inchangée n'est pas renvoyée.
    await tester.enterText(field('Nom'), 'Alaoui');
    await submit(tester);
    expect(f.auth.updates.last.category, isNull);
    expect(f.auth.profile.version, 3);
  });

  testWidgets('catégorie verrouillée : liste inactive et explication', (tester) async {
    final f = M1Fixture()..auth.set(locked: true);
    await open(tester, f);
    final list = tester.widget<DropdownButtonFormField<String>>(find.byKey(const Key('profile-category')));
    expect(list.onChanged, isNull);
    expect(find.textContaining('Une leçon a déjà été confirmée'), findsOneWidget);
  });

  testWidgets('leçon confirmée entre-temps : refus expliqué, puis rechargement', (tester) async {
    final f = M1Fixture();
    await open(tester, f);
    f.auth.nextFailure = const DomainFailure(code: 'LICENSE_CATEGORY_LOCKED', message: 'x', statusCode: 409);
    await choose(tester, 'C – Poids lourd');
    await submit(tester);
    expect(find.textContaining('Une leçon a déjà été confirmée'), findsOneWidget);
    f.auth.set(locked: true);
    await tester.tap(find.text('Recharger'));
    await tester.pumpAndSettle();
    expect(find.text('B – Voiture'), findsOneWidget);
    await submit(tester);
    expect(f.auth.updates.single.category, isNull);
  });

  testWidgets('version périmée : message et rechargement des valeurs du serveur', (tester) async {
    final f = M1Fixture();
    await open(tester, f);
    f.auth.set(first: 'Selma', version: 5);
    await submit(tester);
    expect(find.text('Modifié entre-temps : rechargez puis recommencez.'), findsOneWidget);
    await tester.tap(find.text('Recharger'));
    await tester.pumpAndSettle();
    expect(find.text('Selma'), findsOneWidget);
  });

  testWidgets('téléphone invalide, ou retiré sans email : aucun envoi', (tester) async {
    final f = M1Fixture()..auth.set(email: null);
    await open(tester, f);
    await tester.enterText(field('Téléphone'), '0612');
    await submit(tester);
    expect(find.textContaining('Numéro marocain attendu'), findsOneWidget);
    await tester.enterText(field('Téléphone'), '');
    await tester.pump();
    await submit(tester);
    expect(find.text('Email ou téléphone obligatoire.'), findsOneWidget);
    expect(f.auth.updates, isEmpty);
  });

  testWidgets('prénom et nom invalides : message sous chaque champ, aucun envoi', (tester) async {
    final f = M1Fixture();
    await open(tester, f);
    await tester.enterText(field('Prénom'), 'Salma2');
    await tester.enterText(field('Nom'), '@@');
    await submit(tester);
    expect(find.descendant(of: field('Prénom'), matching: find.text('Prénom invalide : lettres uniquement.')), findsOneWidget);
    expect(find.descendant(of: field('Nom'), matching: find.text('Nom invalide : lettres uniquement.')), findsOneWidget);
    expect(f.auth.updates, isEmpty);
  });

  for (final (apiField, label, message) in [
    ('firstName', 'Prénom', 'Prénom invalide : lettres uniquement.'),
    ('lastName', 'Nom', 'Nom invalide : lettres uniquement.'),
  ]) {
    testWidgets('INVALID_NAME du serveur sur $apiField : message sous ce champ seulement', (tester) async {
      final f = M1Fixture();
      await open(tester, f);
      f.auth.nextFailure = DomainFailure(
          code: 'INVALID_NAME', message: 'refus serveur', statusCode: 400, fields: {apiField: 'refus serveur'});
      await submit(tester);
      expect(find.descendant(of: field(label), matching: find.text(message)), findsOneWidget);
      expect(find.textContaining('lettres uniquement'), findsOneWidget);
      expect(find.byKey(const Key('auth-error')), findsNothing);
      expect(find.text('refus serveur'), findsNothing);
    });
  }

  testWidgets('catégorie que l’école ne propose plus : gardée par l’élève', (tester) async {
    final f = M1Fixture()..auth.set(category: 'D');
    await open(tester, f);
    expect(find.text('D – Transport en commun'), findsOneWidget);
    await submit(tester);
    expect(f.auth.updates.single.category, isNull);
  });

  testWidgets('personnel : pas de catégorie visée', (tester) async {
    final f = M1Fixture(role: UserRole.instructor);
    await open(tester, f);
    expect(find.byKey(const Key('profile-category')), findsNothing);
    await submit(tester);
    expect(f.auth.updates.single.category, isNull);
  });

  testWidgets('photo : choisie dans la galerie, refusée si trop lourde, supprimée', (tester) async {
    final f = M1Fixture();
    await open(tester, f);
    expect(find.text('SB'), findsOneWidget);
    expect(find.text('Supprimer la photo'), findsNothing);

    f.auth.set(photoPath: '/api/v1/users/u-1/photo');
    await tester.tap(find.text('Galerie'));
    await tester.pumpAndSettle();
    expect(f.device.picks, [PickSource.gallery]);
    expect(f.dossiers.photos, hasLength(1));
    expect(find.byKey(const Key('profile-photo')), findsOneWidget);

    f.device.next = LocalFile(name: 'p.jpg', contentType: 'image/jpeg', bytes: Uint8List(3 * 1024 * 1024));
    await tester.tap(find.text('Photographier'));
    await tester.pumpAndSettle();
    expect(find.text('Photo de 2 Mo au maximum.'), findsOneWidget);
    expect(f.dossiers.photos, hasLength(1));

    await tester.tap(find.text('Supprimer la photo'));
    await tester.pumpAndSettle();
    expect(f.dossiers.photosRemoved, 1);
  });

  testWidgets('option biométrique : activée après vérification, puis désactivée', (tester) async {
    final f = M1Fixture();
    await f.biometrics.sessionOpened('u-1', justSignedIn: false);
    await open(tester, f);
    f.authenticator.accept = false;
    await tester.tap(find.byType(Switch));
    await tester.pumpAndSettle();
    expect(find.text('Déverrouillage biométrique non activé.'), findsOneWidget);
    f.authenticator.accept = true;
    await tester.tap(find.byType(Switch));
    await tester.pumpAndSettle();
    expect(f.biometricPreferences.enabled, 'u-1');
    await tester.tap(find.byType(Switch));
    await tester.pumpAndSettle();
    expect(f.biometricPreferences.enabled, isNull);
  });

  testWidgets('sans capteur : option inactive', (tester) async {
    final f = M1Fixture()..authenticator.available = false;
    await f.biometrics.sessionOpened('u-1', justSignedIn: true);
    await open(tester, f);
    expect(tester.widget<Switch>(find.byType(Switch)).onChanged, isNull);
    expect(find.textContaining('Aucune empreinte'), findsOneWidget);
  });
}
