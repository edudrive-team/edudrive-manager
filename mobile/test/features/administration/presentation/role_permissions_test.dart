import 'package:edudrive_mobile/features/auth/domain/entities/admin_permission.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

void main() {
  Finder cell(UserRole role, AdminPermission p) => find.byKey(Key('${role.name}-${p.name}'));
  FilterChip chip(WidgetTester tester, UserRole role, AdminPermission p) => tester.widget(cell(role, p));

  Future<M1Fixture> open(WidgetTester tester, {Locale locale = const Locale('fr')}) async {
    tester.view
      ..physicalSize = const Size(400, 2600)
      ..devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final f = M1Fixture(role: UserRole.admin);
    await tester.pumpWidget(f.app('/admin/roles', locale: locale));
    await tester.pumpAndSettle();
    return f;
  }

  testWidgets('matrice complète : une case par droit et par rôle, état du serveur', (tester) async {
    await open(tester);
    expect(find.byType(FilterChip), findsNWidgets(AdminPermission.values.length * 3));
    expect(chip(tester, UserRole.secretary, AdminPermission.studentManage).selected, isTrue);
    expect(chip(tester, UserRole.secretary, AdminPermission.auditRead).selected, isFalse);
    expect(chip(tester, UserRole.instructor, AdminPermission.studentRead).selected, isFalse);
  });

  testWidgets('retirer puis rendre un droit au secrétariat', (tester) async {
    final f = await open(tester);
    await tester.tap(cell(UserRole.secretary, AdminPermission.packageAdjust));
    await tester.pumpAndSettle();
    expect(chip(tester, UserRole.secretary, AdminPermission.packageAdjust).selected, isFalse);
    expect(find.text('Attribuer, ajuster et prolonger les forfaits : retiré (Secrétaire).'), findsOneWidget);
    await tester.tap(cell(UserRole.secretary, AdminPermission.packageAdjust));
    await tester.pumpAndSettle();
    expect(f.settings.rightChanges, [
      (UserRole.secretary, AdminPermission.packageAdjust, false),
      (UserRole.secretary, AdminPermission.packageAdjust, true),
    ]);
  });

  testWidgets('garde-fou : l’administrateur garde personnel et configuration', (tester) async {
    final f = await open(tester);
    for (final p in [AdminPermission.staffManage, AdminPermission.settingsEdit]) {
      expect(chip(tester, UserRole.admin, p).onSelected, isNull);
      expect(chip(tester, UserRole.admin, p).tooltip, 'L’administrateur garde toujours ce droit.');
      await tester.tap(cell(UserRole.admin, p), warnIfMissed: false);
    }
    await tester.pumpAndSettle();
    expect(f.settings.rightChanges, isEmpty);
    expect(chip(tester, UserRole.admin, AdminPermission.auditRead).onSelected, isNotNull);
  });

  testWidgets('refus du serveur : message traduit, case inchangée', (tester) async {
    final f = await open(tester);
    f.settings.nextFailure = networkDown;
    await tester.tap(cell(UserRole.secretary, AdminPermission.auditRead));
    await tester.pumpAndSettle();
    expect(chip(tester, UserRole.secretary, AdminPermission.auditRead).selected, isFalse);
    expect(find.byType(SnackBar), findsOneWidget);
  });

  testWidgets('en arabe', (tester) async {
    await open(tester, locale: const Locale('ar'));
    expect(find.text('الصلاحيات حسب الدور'), findsOneWidget);
    expect(find.text('إدارة الموظفين'), findsOneWidget);
  });

  testWidgets('fiche élève en lecture seule : aucun bouton de modification', (tester) async {
    final f = M1Fixture(role: UserRole.secretary, permissions: {AdminPermission.studentRead});
    f.accounts.students = [student('s-1', 'Salma', 'Berrada')];
    await tester.pumpWidget(f.app('/admin/students/s-1'));
    await tester.pumpAndSettle();
    expect(find.text('Salma Berrada'), findsOneWidget);
    for (final icon in [
      Icons.edit_outlined,
      Icons.person_pin_outlined, // le référent reste affiché, sans le bouton
      Icons.upload_file,
      Icons.card_membership_outlined,
      Icons.add_a_photo_outlined,
    ]) {
      expect(find.ancestor(of: find.byIcon(icon), matching: find.bySubtype<ButtonStyleButton>()), findsNothing);
    }
  });
}
