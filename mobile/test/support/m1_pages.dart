import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/activation_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/forgot_password_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/login_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/register_page.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:material_ui/material_ui.dart';

import 'auth_app.dart';
import 'm1_fakes.dart';

/// Tous les écrans de M1, avec des données, pour les contrôles d'accessibilité.

final authPages = <String, Widget Function(AuthFixture f)>{
  'connexion': (f) => LoginPage(auth: AuthUseCases(f.repository, google: f.google)),
  'inscription': (f) {
    final auth = AuthUseCases(f.repository, google: f.google);
    return RegisterPage(
      registerStudent: auth.registerStudent,
      activateAccount: auth.activateAccount,
      offeredCategories: auth.offeredCategories,
      googleLogin: auth.googleLogin,
    );
  },
  'activation': (f) =>
      ActivationPage(activateAccount: AuthUseCases(f.repository).activateAccount, identifier: 'salma@exemple.ma'),
  'mot de passe oublié': (f) =>
      ForgotPasswordPage(resetPassword: AuthUseCases(f.repository).resetPassword, identifier: ''),
};

M1Fixture filledFixture(UserRole role) {
  final f = M1Fixture(role: role);
  f.accounts
    ..students = [student('s-1', 'Abderrahmane', 'Benkirane-Alaoui')]
    ..staff = [instructor('i-1', 'Mohammed-Amine', 'Bensouda')];
  f.auth.set(role: role);
  f.packages
    ..mine = package()
    ..byStudent['s-1'] = [package()]
    ..catalog = [offer('o-1', 'Formule accélérée 20 heures')]
    ..tracked = [
      PackageOverviewItem(
        studentId: 's-1',
        firstName: 'Abderrahmane',
        lastName: 'Benkirane-Alaoui',
        package: package(),
      ),
    ];
  f.privacy.pending = [erasure('e-1', 'Abderrahmane', 'Benkirane-Alaoui')];
  f.audit.records = [
    auditRecord('a-1', 'USERS', 'ROLE_PERMISSION_CHANGED', DateTime(2026, 12, 20), entityId: 'SECRETARY'),
  ];
  f.dossiers.dossiers['s-1'] = Dossier(
    studentId: 's-1',
    complete: false,
    checklist: const [
      ChecklistItem(
        type: DocumentType.nationalId,
        label: 'Carte nationale d’identité',
        required: true,
        status: ChecklistStatus.pending,
        documentId: 'd-1',
      ),
      ChecklistItem(
        type: DocumentType.medicalCertificate,
        label: 'Certificat médical',
        required: true,
        status: ChecklistStatus.missing,
        documentId: null,
      ),
    ],
    documents: [document('d-1', DocumentType.nationalId, 'Carte nationale d’identité', DocumentStatus.pending)],
  );
  return f;
}

const m1Pages = {
  '/profile': UserRole.student,
  '/profile/password': UserRole.student,
  '/packages/mine': UserRole.student,
  '/packages/mine/ledger': UserRole.student,
  '/admin/students': UserRole.admin,
  '/admin/students/new': UserRole.admin,
  '/admin/students/s-1': UserRole.admin,
  '/admin/students/s-1/edit': UserRole.admin,
  '/admin/students/s-1/package': UserRole.admin,
  '/admin/packages': UserRole.admin,
  '/admin/staff': UserRole.admin,
  '/admin/staff/new': UserRole.admin,
  '/admin/staff/i-1': UserRole.admin,
  '/admin/offers': UserRole.admin,
  '/admin/offers/new': UserRole.admin,
  '/admin/settings': UserRole.admin,
  '/admin/erasure-requests': UserRole.admin,
  '/admin/audit': UserRole.admin,
  '/admin/roles': UserRole.admin,
};
