import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/admin_permission.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';

import '../support/m1_fakes.dart';

void main() {
  const everyone = {UserRole.student, UserRole.instructor, UserRole.secretary, UserRole.admin};
  const office = {UserRole.secretary, UserRole.admin};
  const admin = {UserRole.admin};
  const expected = {
    '/profile': everyone,
    '/profile/password': everyone,
    '/admin/packages': office,
    '/packages/mine': {UserRole.student},
    '/admin/students': office,
    '/admin/students/s-1': office,
    '/admin/students/s-1/package': office,
    '/admin/students/s-1/edit': office,
    '/admin/offers': admin,
    '/admin/offers/new': admin,
    '/admin/offers/o-1': admin,
    '/admin/audit': admin,
    '/admin/staff': admin,
    '/admin/staff/new': admin,
    '/admin/staff/i-1': admin,
    '/admin/settings': admin,
    '/admin/erasure-requests': admin,
    '/admin/roles': admin,
  };

  test('chaque chemin n’est ouvert qu’aux rôles prévus, jamais sans session', () {
    for (final MapEntry(key: path, value: roles) in expected.entries) {
      expect(isM1Path(path), isTrue, reason: path);
      expect(m1RouteAllowed(null, path), isFalse, reason: path);
      for (final role in UserRole.values) {
        expect(m1RouteAllowed(role, path), roles.contains(role), reason: '$path ${role.name}');
      }
    }
  });

  test('chemins inconnus ou trop longs : hors de M1', () {
    for (final path in ['/admin', '/admin/staff/', '/admin/staff/i-1/autre', '/admin/settings/x', '/profile/x', '/admin/packages/x', '/admin/offers/o-1/x', '/admin/students/s-1/edit/x']) {
      expect(isM1Path(path), isFalse, reason: path);
      expect(m1RouteAllowed(UserRole.admin, path), isFalse, reason: path);
    }
  });

  test('menu : profil pour tous, administration pour l’administrateur seul', () {
    expect(m1MenuPaths(UserRole.student), ['/packages/mine', '/profile']);
    expect(m1MenuPaths(UserRole.instructor), ['/profile']);
    expect(m1MenuPaths(UserRole.secretary), ['/admin/students', '/admin/packages', '/profile']);
    expect(m1MenuPaths(UserRole.admin), [
      '/admin/students',
      '/admin/packages',
      '/admin/staff',
      '/admin/offers',
      '/admin/settings',
      '/admin/erasure-requests',
      '/admin/audit',
      '/admin/roles',
      '/profile',
    ]);
  });

  test('menu et routes suivent les droits de la session, pas seulement le rôle', () {
    expect(m1MenuPaths(UserRole.secretary, {AdminPermission.studentRead, AdminPermission.auditRead}),
        ['/admin/students', '/admin/audit', '/profile']);
    expect(m1RouteAllowed(UserRole.secretary, '/admin/students/s-1', {AdminPermission.studentRead}), isTrue);
    expect(m1RouteAllowed(UserRole.secretary, '/admin/students/s-1/edit', {AdminPermission.studentRead}), isFalse);
    // La fiche forfait demande les deux lectures ; modifier permet de lire.
    expect(m1RouteAllowed(UserRole.secretary, '/admin/students/s-1/package', {AdminPermission.packageRead}), isFalse);
    expect(
        m1RouteAllowed(UserRole.secretary, '/admin/students/s-1/package',
            {AdminPermission.packageAdjust, AdminPermission.studentManage}),
        isTrue);
    // Tous les droits ne donnent pas celui d'en distribuer ; l'administrateur le garde toujours.
    expect(m1RouteAllowed(UserRole.secretary, '/admin/roles', AdminPermission.values.toSet()), isFalse);
    expect(m1MenuPaths(UserRole.admin, {}), ['/admin/roles', '/profile']);
  });

  testWidgets('un droit retiré ferme l’écran avant toute requête', (tester) async {
    final f = M1Fixture(role: UserRole.secretary, permissions: {AdminPermission.packageRead});
    await tester.pumpWidget(f.app('/admin/students'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    expect(f.accounts.searches, isEmpty);
  });

  for (final path in [
    '/admin/staff',
    '/admin/staff/i-1',
    '/admin/offers',
    '/admin/offers/new',
    '/admin/offers/o-1',
    '/admin/settings',
    '/admin/erasure-requests',
  ]) {
    testWidgets('$path refusé à la secrétaire avant de construire la page', (tester) async {
      await tester.pumpWidget(M1Fixture(role: UserRole.secretary).app(path));
      await tester.pumpAndSettle();
      expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    });
  }

  for (final role in [UserRole.student, UserRole.instructor]) {
    testWidgets('suivi des forfaits refusé au rôle ${role.name}', (tester) async {
      final f = M1Fixture(role: role);
      await tester.pumpWidget(f.app('/admin/packages'));
      await tester.pumpAndSettle();
      expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
      expect(f.packages.overviews, isEmpty);
    });

    testWidgets('modification d’un élève refusée au rôle ${role.name}', (tester) async {
      await tester.pumpWidget(M1Fixture(role: role).app('/admin/students/s-1/edit'));
      await tester.pumpAndSettle();
      expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    });
  }
}
