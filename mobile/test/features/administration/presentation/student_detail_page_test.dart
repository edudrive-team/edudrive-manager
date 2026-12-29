import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'dart:typed_data';

import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/document_files.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

/// Fiche entière à l'écran : la ListView ne construit pas ce qui est hors de la vue.
void tall(WidgetTester tester) {
  tester.view.physicalSize = const Size(1000, 2400);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
}

M1Fixture fixture(UserRole role) {
  final salma = student('s-1', 'Salma', 'Berrada');
  final f = M1Fixture(role: role)
    ..accounts.students = [
      StudentAccount(
        id: salma.id,
        firstName: salma.firstName,
        lastName: salma.lastName,
        email: salma.email,
        phone: salma.phone,
        accountStatus: salma.accountStatus,
        licenseCategory: 'B',
        studentStatus: salma.studentStatus,
        referentInstructorId: 'i-1',
        version: 1,
      ),
    ]
    ..accounts.staff = [instructor('i-1', 'Karim', 'Idrissi')];
  f.dossiers.dossiers['s-1'] = Dossier(
    studentId: 's-1',
    complete: false,
    checklist: const [
      ChecklistItem(
          type: DocumentType.nationalId, label: 'CIN', required: true, status: ChecklistStatus.pending, documentId: 'd-1'),
      ChecklistItem(
          type: DocumentType.medicalCertificate,
          label: 'Certificat médical',
          required: true,
          status: ChecklistStatus.missing,
          documentId: null),
    ],
    documents: [
      document('d-1', DocumentType.nationalId, 'CIN', DocumentStatus.pending),
      document('d-2', DocumentType.proofOfAddress, 'Justificatif de domicile', DocumentStatus.pending),
    ],
  );
  return f;
}

void main() {
  testWidgets('depuis la liste, la secrétaire ouvre la fiche : identité, référent, dossier et pièces', (tester) async {
    final f = fixture(UserRole.secretary);
    await tester.pumpWidget(f.app('/admin/students'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Salma Berrada'));
    await tester.pumpAndSettle();

    expect(find.text('Fiche élève'), findsOneWidget);
    expect(find.text('Référent : Karim Idrissi'), findsOneWidget);
    expect(find.text('Incomplet'), findsOneWidget);
    expect(find.text('Certificat médical'), findsOneWidget);
    expect(find.text('Manquante'), findsOneWidget);
    expect(f.dossiers.opened, 1);
  });

  testWidgets('valider une pièce puis en refuser une autre avec motif obligatoire', (tester) async {
    tall(tester);
    final f = fixture(UserRole.admin);
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();

    final cin = find.byKey(const ValueKey('document-d-1'));
    await tester.tap(find.descendant(of: cin, matching: find.text('Valider')));
    await tester.pumpAndSettle();
    expect(f.dossiers.reviews.single, ('d-1', ReviewDecision.validated, null));
    expect(find.text('Pièce validée.'), findsOneWidget);

    final address = find.byKey(const ValueKey('document-d-2'));
    await tester.tap(find.descendant(of: address, matching: find.text('Refuser')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Refuser la pièce'));
    await tester.pumpAndSettle();
    expect(find.text('Motif obligatoire.'), findsOneWidget);
    expect(f.dossiers.reviews, hasLength(1), reason: 'rien envoyé sans motif');

    await tester.enterText(find.byType(TextFormField), 'Document illisible');
    await tester.tap(find.text('Refuser la pièce'));
    await tester.pumpAndSettle();
    expect(f.dossiers.reviews.last, ('d-2', ReviewDecision.rejected, 'Document illisible'));
    expect(find.text('Motif du refus : Document illisible'), findsOneWidget);
  });

  testWidgets('pièce manquante : la secrétaire la photographie depuis la liste du dossier', (tester) async {
    tall(tester);
    final f = fixture(UserRole.secretary);
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();

    await tester.tap(find.byTooltip('Ajouter : Certificat médical'));
    await tester.pumpAndSettle();
    expect(find.text('Date de validité (facultative)'), findsOneWidget, reason: 'seul le certificat expire');
    await tester.tap(find.text('Photographier'));
    await tester.pumpAndSettle();

    expect(f.device.picks, [PickSource.camera]);
    final (studentId, type, file, _) = f.dossiers.uploads.single;
    expect((studentId, type, file.name), ('s-1', DocumentType.medicalCertificate, 'cin.jpg'));
    expect(find.text('Pièce envoyée.'), findsOneWidget);
    expect(find.text('Pièce envoyée 1'), findsOneWidget);
    expect(find.byTooltip('Ajouter : Certificat médical'), findsNothing, reason: 'pièce désormais à vérifier');
  });

  testWidgets('envoi depuis la galerie, type choisi ; fichier trop lourd refusé sans envoi', (tester) async {
    tall(tester);
    final f = fixture(UserRole.admin);
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();

    f.device.next = LocalFile(name: 'scan.png', contentType: 'image/png', bytes: Uint8List(LocalFile.maxDocumentBytes + 1));
    await tester.tap(find.text('Ajouter une pièce'));
    await tester.pumpAndSettle();
    await tester.tap(find.byType(DropdownButtonFormField<DocumentType>));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Justificatif de domicile').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Galerie'));
    await tester.pumpAndSettle();
    expect(find.text('Fichier de 5 Mo au maximum.'), findsOneWidget);
    expect(f.dossiers.uploads, isEmpty);

    f.device.next = null; // l'utilisateur renonce dans la galerie
    await tester.tap(find.text('Ajouter une pièce'));
    await tester.pumpAndSettle();
    await tester.tap(find.byType(DropdownButtonFormField<DocumentType>));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Justificatif de domicile').last);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Galerie'));
    await tester.pumpAndSettle();
    expect(f.dossiers.uploads, isEmpty);
    expect(find.text('Ajouter une pièce'), findsOneWidget);
  });

  testWidgets('télécharger une pièce : enregistrée puis ouverte, ou partagée faute d’application', (tester) async {
    tall(tester);
    final f = fixture(UserRole.secretary);
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();

    await tester.tap(find.byTooltip('Télécharger : d-1.pdf'));
    await tester.pumpAndSettle();
    expect(f.dossiers.downloads, ['/api/v1/admin/students/s-1/documents/d-1/file']);
    expect(f.device.opened, ['/tmp/cin.pdf']);
    expect(f.device.shared, isEmpty);

    f.device.canOpen = false;
    await tester.tap(find.byTooltip('Télécharger : d-2.pdf'));
    await tester.pumpAndSettle();
    expect(f.device.shared, ['/tmp/cin.pdf']);
    expect(find.text('Aucune application pour ouvrir ce fichier : partage proposé.'), findsOneWidget);
  });

  testWidgets('élève inconnu : message du serveur', (tester) async {
    final f = fixture(UserRole.secretary);
    await tester.pumpWidget(f.app('/admin/students/s-404'));
    await tester.pumpAndSettle();
    expect(find.text('Élève introuvable.'), findsOneWidget);
  });

  testWidgets('un élève ne peut pas ouvrir la fiche d’un autre', (tester) async {
    final f = fixture(UserRole.student);
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    expect(f.dossiers.opened, 0, reason: 'aucune consultation tracée');
  });
}
