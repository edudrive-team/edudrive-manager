import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';

import '../support/m1_fakes.dart';

void main() {
  const everyone = {UserRole.student, UserRole.instructor, UserRole.secretary, UserRole.admin};
  const office = {UserRole.secretary, UserRole.admin};
  const admin = {UserRole.admin};
  const expected = {
    '/profile': everyone,
    '/packages/mine': {UserRole.student},
    '/admin/students': office,
    '/admin/students/s-1': office,
    '/admin/students/s-1/package': office,
    '/admin/audit': admin,
    '/admin/staff': admin,
    '/admin/staff/new': admin,
    '/admin/staff/i-1': admin,
    '/admin/settings': admin,
    '/admin/erasure-requests': admin,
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
    for (final path in ['/admin', '/admin/staff/', '/admin/staff/i-1/autre', '/admin/settings/x', '/profile/x']) {
      expect(isM1Path(path), isFalse, reason: path);
      expect(m1RouteAllowed(UserRole.admin, path), isFalse, reason: path);
    }
  });

  test('menu : profil pour tous, administration pour l’administrateur seul', () {
    expect(m1MenuPaths(UserRole.student), ['/packages/mine', '/profile']);
    expect(m1MenuPaths(UserRole.instructor), ['/profile']);
    expect(m1MenuPaths(UserRole.secretary), ['/admin/students', '/profile']);
    expect(m1MenuPaths(UserRole.admin), [
      '/admin/students',
      '/admin/staff',
      '/admin/settings',
      '/admin/erasure-requests',
      '/admin/audit',
      '/profile',
    ]);
  });

  for (final path in ['/admin/staff', '/admin/staff/i-1', '/admin/settings', '/admin/erasure-requests']) {
    testWidgets('$path refusé à la secrétaire avant de construire la page', (tester) async {
      await tester.pumpWidget(M1Fixture(role: UserRole.secretary).app(path));
      await tester.pumpAndSettle();
      expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    });
  }
}
