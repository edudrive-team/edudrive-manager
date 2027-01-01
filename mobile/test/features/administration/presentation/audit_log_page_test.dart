import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/audit.dart';
import 'package:edudrive_mobile/features/administration/domain/usecases/administration_usecases.dart';
import 'package:edudrive_mobile/features/administration/presentation/state/audit_log_controller.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

void tall(WidgetTester tester) {
  tester.view.physicalSize = const Size(1000, 2400);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
}

final journal = [
  auditRecord('a1', 'PACKAGES', 'PACKAGE_ADJUSTED', DateTime(2026, 12, 18, 10),
      entityId: 's-1', newValues: {'minutes': 60, 'reason': 'Leçon offerte'}),
  auditRecord('a2', 'AUTH', 'LOGIN_SUCCESS', DateTime(2026, 12, 19, 8)),
  auditRecord('a3', 'ADMINISTRATION', 'DOSSIER_VIEWED', DateTime(2026, 12, 20, 9), entityId: 's-2'),
];

void main() {
  group('contrôleur', () {
    test('date de fin avant le début : refus du domaine affiché, aucun appel', () async {
      final audit = FakeAudit()..records = journal;
      final c = AuditLogController(BrowseAuditLog(audit));
      await c.apply(AuditFilter(from: DateTime(2026, 12, 20), to: DateTime(2026, 12, 1)));
      expect(c.error, isNotNull);
      expect(audit.searches, isEmpty);
    });

    test('pagination et filtre conservé d’une page à l’autre', () async {
      final audit = FakeAudit()
        ..records = [for (var i = 0; i < 5; i++) auditRecord('r$i', 'AUTH', 'LOGIN_SUCCESS', DateTime(2026, 12, i + 1))];
      final c = AuditLogController(BrowseAuditLog(audit), pageSize: 2, initial: const AuditFilter(module: 'AUTH'));
      await c.start();
      await c.loadMore();
      await c.loadMore();
      expect(c.items, hasLength(5));
      expect(audit.searches.map((s) => (s.page, s.module)), [(0, 'AUTH'), (1, 'AUTH'), (2, 'AUTH')]);
    });
  });

  testWidgets('l’administrateur consulte le journal, filtre par module et lit le détail', (tester) async {
    tall(tester);
    final f = M1Fixture(role: UserRole.admin)..audit.records = journal;
    await tester.pumpWidget(f.app('/admin/audit'));
    await tester.pumpAndSettle();

    expect(find.text('Journal d’audit'), findsOneWidget);
    expect(find.text('3 traces'), findsOneWidget);
    expect(find.textContaining('Nora Admin (ADMIN) · 10.0.0.2'), findsNWidgets(3));

    await tester.tap(find.byType(DropdownMenu<String?>).first);
    await tester.pumpAndSettle();
    await tester.tap(find.text('PACKAGES').last);
    await tester.pumpAndSettle();
    expect(f.audit.searches.last.module, 'PACKAGES');
    expect(find.text('1 trace'), findsOneWidget);

    await tester.tap(find.text('PACKAGE_ADJUSTED · PACKAGES'));
    await tester.pumpAndSettle();
    expect(find.text('Après'), findsOneWidget);
    expect(find.textContaining('"reason": "Leçon offerte"'), findsOneWidget);
  });

  testWidgets('depuis la fiche élève, l’admin ouvre le journal filtré sur cet élève', (tester) async {
    tall(tester);
    final f = M1Fixture(role: UserRole.admin)
      ..accounts.students = [student('s-1', 'Salma', 'Berrada')]
      ..audit.records = journal;
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Journal de cet élève'));
    await tester.pumpAndSettle();

    expect(f.audit.searches.last.entityId, 's-1');
    expect(find.text('1 trace'), findsOneWidget);
    await tester.tap(find.byTooltip('Retirer ce filtre'));
    await tester.pumpAndSettle();
    expect(find.text('3 traces'), findsOneWidget);
  });

  testWidgets('la secrétaire ne voit pas le lien vers le journal sur la fiche', (tester) async {
    tall(tester);
    final f = M1Fixture(role: UserRole.secretary)
      ..accounts.students = [student('s-1', 'Salma', 'Berrada')]
      ..audit.records = journal;
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();
    expect(find.text('Forfait'), findsOneWidget);
    expect(find.text('Journal de cet élève'), findsNothing);
  });

  testWidgets('la secrétaire ne peut pas ouvrir le journal ; menus par rôle', (tester) async {
    final f = M1Fixture(role: UserRole.secretary)..audit.records = journal;
    await tester.pumpWidget(f.app('/admin/audit'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    expect(f.audit.searches, isEmpty);
    expect(m1MenuPaths(UserRole.secretary), ['/admin/students', '/admin/packages', '/profile']);
    expect(m1MenuPaths(UserRole.admin), containsAll(['/admin/students', '/admin/audit']));
    expect(m1MenuPaths(UserRole.student), ['/packages/mine', '/profile']);
    expect(m1MenuPaths(UserRole.instructor), ['/profile']);
  });
}
