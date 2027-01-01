import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/contacts.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart' show field, submit;
import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show fixture, tall;

M1Fixture withStudent(
  UserRole role, {
  AccountStatus status = AccountStatus.active,
  PendingContacts pending = PendingContacts.none,
  DateTime? invitedAt,
}) {
  final f = fixture(role), s = f.accounts.students.single;
  return f
    ..accounts.students = [
      StudentAccount(
        id: s.id,
        firstName: s.firstName,
        lastName: s.lastName,
        email: s.email,
        phone: s.phone,
        accountStatus: status,
        licenseCategory: s.licenseCategory,
        studentStatus: s.studentStatus,
        referentInstructorId: s.referentInstructorId,
        version: s.version,
        pending: pending,
        invitedAt: invitedAt,
      ),
    ];
}

void main() {
  Future<void> open(WidgetTester tester, M1Fixture f, String path) async {
    tall(tester);
    await tester.pumpWidget(f.app(path));
    await tester.pumpAndSettle();
  }

  Future<void> tap(WidgetTester tester, String key) async {
    await tester.tap(find.byKey(Key(key)));
    await tester.pumpAndSettle();
  }

  Future<void> typeCode(WidgetTester tester, String code) async {
    final dialog = find.byType(AlertDialog);
    await tester.enterText(find.descendant(of: dialog, matching: find.byType(TextFormField)), code);
    await tester.tap(find.descendant(of: dialog, matching: find.byKey(const Key('auth-submit'))));
    await tester.pumpAndSettle();
  }

  testWidgets('fiche élève : invitation envoyée, puis renvoyée par la secrétaire', (tester) async {
    final f = withStudent(UserRole.secretary, status: AccountStatus.pending, invitedAt: DateTime(2027, 1, 2, 9, 30));
    await open(tester, f, '/admin/students/s-1');
    expect(find.text('Invitation envoyée le 02/01/2027 09:30'), findsOneWidget);

    f.accounts.nextFailure = const DomainFailure(code: 'CODE_RECENTLY_SENT', message: 'x', statusCode: 429);
    await tap(tester, 'resend-invitation');
    expect(find.textContaining('Patientez une minute'), findsOneWidget);
    expect(f.accounts.contactActions, isEmpty);

    await tap(tester, 'resend-invitation');
    expect(f.accounts.contactActions, ['students s-1 invite']);
    expect(find.textContaining('Le lien précédent ne fonctionne plus'), findsOneWidget);
  });

  testWidgets('fiche élève : compte activé, plus d’invitation à renvoyer', (tester) async {
    await open(tester, withStudent(UserRole.secretary, invitedAt: DateTime(2027)), '/admin/students/s-1');
    expect(find.text('Activé'), findsOneWidget);
    expect(find.byKey(const Key('resend-invitation')), findsNothing);
    expect(find.byKey(const Key('pending-contacts')), findsNothing);
  });

  testWidgets('compte en attente : l’administrateur peut le désactiver, pas l’activer à la main', (tester) async {
    await open(tester, withStudent(UserRole.admin, status: AccountStatus.pending), '/admin/students/s-1');
    expect(find.text('Compte à activer'), findsOneWidget);
    expect(find.text('Envoyer l’invitation'), findsOneWidget);
    expect(find.text('Désactiver le compte'), findsOneWidget);
    expect(find.text('Activer le compte'), findsNothing);
  });

  testWidgets('au guichet : code refusé puis accepté pour le nouveau téléphone', (tester) async {
    final f = withStudent(UserRole.secretary, pending: const PendingContacts(phone: '+212600000000'));
    await open(tester, f, '/admin/students/s-1');
    expect(find.text('Nouveau téléphone à confirmer'), findsOneWidget);
    await tap(tester, 'send-phone');
    expect(find.text('Code envoyé au nouveau contact.'), findsOneWidget);

    await tap(tester, 'confirm-phone');
    await typeCode(tester, '12');
    expect(find.text('Le code comporte 6 chiffres.'), findsOneWidget);
    await typeCode(tester, '000000');
    expect(find.byKey(const Key('auth-error')), findsOneWidget);
    expect(find.byType(AlertDialog), findsOneWidget, reason: 'on peut corriger le code');
    await typeCode(tester, '123456');
    expect(find.byType(AlertDialog), findsNothing);
    expect(f.accounts.contactActions,
        ['students s-1 send phone', 'students s-1 confirm phone 000000', 'students s-1 confirm phone 123456']);
  });

  testWidgets('téléphone donné à l’inscription : rien à confirmer avant l’activation', (tester) async {
    final f = withStudent(UserRole.secretary,
        status: AccountStatus.pending, pending: const PendingContacts(phone: '+212600000000'));
    await open(tester, f, '/admin/students/s-1');
    expect(find.text('+212600000000'), findsOneWidget);
    expect(find.byKey(const Key('send-phone')), findsNothing);
    await tap(tester, 'cancel-phone');
    expect(f.accounts.contactActions, ['students s-1 cancel phone']);
  });

  testWidgets('personnel : mêmes actions sur la fiche', (tester) async {
    final f = M1Fixture(role: UserRole.admin)
      ..accounts.staff = [
        const StaffMember(
          id: 'x-1',
          role: UserRole.secretary,
          firstName: 'Nadia',
          lastName: 'Tazi',
          email: 'nadia@exemple.ma',
          phone: null,
          accountStatus: AccountStatus.pending,
          categories: [],
          version: 0,
        ),
      ];
    await open(tester, f, '/admin/staff/x-1');
    await tap(tester, 'resend-invitation');
    expect(f.accounts.contactActions, ['staff x-1 invite']);
  });

  testWidgets('profil : le nouvel email attend son code, l’ancien reste utilisé', (tester) async {
    final f = M1Fixture();
    await open(tester, f, '/profile');
    await tester.enterText(field('Email'), 'salma.b@exemple.ma');
    await tester.pump();
    await tester.enterText(field('Mot de passe actuel'), 'Secret123!');
    await submit(tester);
    expect(f.auth.updates.single.email, 'salma.b@exemple.ma');
    expect(find.text('Nouvel email à confirmer'), findsOneWidget);
    expect(find.textContaining('l’ancien contact reste utilisé'), findsOneWidget);
    expect(find.text('salma@exemple.ma'), findsOneWidget);

    await tap(tester, 'confirm-email');
    expect(find.text('Code à 6 chiffres envoyé à salma.b@exemple.ma.'), findsOneWidget);
    await typeCode(tester, '123456');
    expect(find.text('Contact confirmé.'), findsOneWidget);
    expect(find.byKey(const Key('pending-contacts')), findsNothing);
    expect(find.text('salma.b@exemple.ma'), findsOneWidget);
    expect(find.text('salma@exemple.ma'), findsNothing);
  });

  testWidgets('profil : mot de passe demandé seulement si un contact change', (tester) async {
    final f = M1Fixture();
    await open(tester, f, '/profile');
    final check = find.byKey(const Key('identity-check'));
    expect(check, findsNothing);
    await tester.enterText(field('Nom'), 'Alaoui');
    await tester.enterText(field('Téléphone'), '06 12 34 56 78');
    await tester.pump();
    expect(check, findsNothing, reason: 'même numéro, écrit autrement');

    await tester.enterText(field('Téléphone'), '0698765432');
    await tester.pump();
    await submit(tester);
    expect(f.auth.proofs, isEmpty, reason: 'mot de passe obligatoire');

    for (final (code, message) in [
      ('INVALID_PASSWORD', 'Mot de passe actuel incorrect.'),
      ('TEMPORARILY_LOCKED', 'Trop d’échecs : réessayez plus tard.'),
    ]) {
      f.auth.nextFailure = DomainFailure(code: code, message: 'x', statusCode: 400);
      await tester.enterText(field('Mot de passe actuel'), 'Faux1234!');
      await submit(tester);
      expect(find.text(message), findsOneWidget);
      expect(find.text('0698765432'), findsOneWidget, reason: 'saisie conservée');
    }

    await tester.enterText(field('Mot de passe actuel'), 'Secret123!');
    await submit(tester);
    expect(f.auth.proofs.last, (password: 'Secret123!', google: null));
    expect(find.text('Nouveau téléphone à confirmer'), findsOneWidget);
    expect(check, findsNothing);
    await submit(tester);
    expect(f.auth.proofs.last, (password: null, google: null), reason: 'plus rien de sensible');
  });

  testWidgets('profil sans mot de passe : reconnexion Google à la place', (tester) async {
    final f = M1Fixture()..auth.set(hasPassword: false);
    await open(tester, f, '/profile');
    await tester.enterText(field('Email'), 'nouveau@exemple.ma');
    await tester.pump();
    expect(find.textContaining('Google vous demandera'), findsOneWidget);
    expect(field('Mot de passe actuel'), findsNothing);

    f.google.token = null;
    await submit(tester);
    expect(find.text('Connexion avec Google annulée.'), findsOneWidget);
    f.google.isAvailable = false;
    await submit(tester);
    expect(find.textContaining('Mot de passe oublié'), findsOneWidget);
    expect(f.auth.proofs, isEmpty);

    f.google
      ..isAvailable = true
      ..token = 'jeton-recent';
    f.auth.nextFailure = const DomainFailure(code: 'GOOGLE_REAUTH_FAILED', message: 'x', statusCode: 400);
    await submit(tester);
    expect(find.textContaining('compte Google lié à ce profil'), findsOneWidget);
    await submit(tester);
    expect(f.auth.proofs.last, (password: null, google: 'jeton-recent'));
    expect(find.text('Nouvel email à confirmer'), findsOneWidget);
  });

  testWidgets('profil : changement annulé', (tester) async {
    final f = M1Fixture()..auth.set(pending: const PendingContacts(email: 'autre@exemple.ma'));
    await open(tester, f, '/profile');
    await tap(tester, 'cancel-email');
    expect(f.auth.contactActions, ['cancel email']);
    expect(find.byKey(const Key('pending-contacts')), findsNothing);
  });
}
