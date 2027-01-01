import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:edudrive_mobile/features/packages/presentation/pages/student_package_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

void main() {
  PackageOverviewItem line(String id, String first, Set<PackageAlert> alerts, {int consumed = 1020}) =>
      PackageOverviewItem(
        studentId: id,
        firstName: first,
        lastName: 'Test',
        package: package(id: 'p-$id', studentId: id, consumed: consumed, alerts: alerts),
      );

  M1Fixture fixture([UserRole role = UserRole.secretary]) => M1Fixture(role: role)
    ..accounts.students = [student('s-1', 'Salma', 'Test')]
    ..packages.tracked = [
      line('s-1', 'Salma', {PackageAlert.lowBalance, PackageAlert.expiringSoon}),
      line('s-2', 'Youssef', {PackageAlert.exhausted}, consumed: 1110),
      line('s-3', 'Ines', {PackageAlert.expired}),
      line('s-4', 'Rachid', {}, consumed: 0),
    ];

  Future<void> open(WidgetTester tester, M1Fixture f, {Locale locale = const Locale('fr')}) async {
    await tester.pumpWidget(f.app('/admin/packages', locale: locale));
    await tester.pumpAndSettle();
  }

  Future<void> filter(WidgetTester tester, String name) async {
    await tester.tap(find.byKey(ValueKey('filter-$name')));
    await tester.pumpAndSettle();
  }

  for (final role in [UserRole.secretary, UserRole.admin]) {
    testWidgets('${role.name} : tous les forfaits, puis un filtre par alerte', (tester) async {
      final f = fixture(role);
      await open(tester, f);
      expect(find.text('Suivi des forfaits'), findsOneWidget);
      expect(find.byType(ListTile), findsNWidgets(4));
      expect(find.textContaining('Formule 20 h · 1 h 30 disponibles · expire le 01/03/2027\nSolde faible · Expiration proche'),
          findsOneWidget);

      for (final (name, alert, who) in [
        ('exhausted', PackageAlert.exhausted, 'Youssef Test'),
        ('lowBalance', PackageAlert.lowBalance, 'Salma Test'),
        ('expiringSoon', PackageAlert.expiringSoon, 'Salma Test'),
        ('expired', PackageAlert.expired, 'Ines Test'),
      ]) {
        await filter(tester, name);
        expect(f.packages.overviews.last, (alert, 0));
        expect(find.byType(ListTile), findsOneWidget, reason: name);
        expect(find.text(who), findsOneWidget);
      }
      await filter(tester, 'all');
      expect(f.packages.overviews.last, (null, 0));
    });
  }

  testWidgets('toucher une ligne ouvre le forfait de l’élève ; filtre gardé et liste relue au retour', (tester) async {
    final f = fixture();
    f.packages.byStudent['s-1'] = [f.packages.tracked.first.package];
    await open(tester, f);
    await filter(tester, 'lowBalance');
    await tester.tap(find.text('Salma Test'));
    await tester.pumpAndSettle();
    expect(tester.widget<StudentPackagePage>(find.byType(StudentPackagePage)).studentId, 's-1');

    f.packages.tracked = []; // heures ajoutées : plus d'alerte
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    expect(f.packages.overviews.last, (PackageAlert.lowBalance, 0));
    expect(find.text('Aucun forfait pour ce filtre.'), findsOneWidget);
  });

  testWidgets('pages suivantes chargées en défilant, avec le même filtre', (tester) async {
    final f = fixture()
      ..packages.tracked = [for (var i = 0; i < 45; i++) line('s-$i', 'Élève$i', {PackageAlert.exhausted})];
    await open(tester, f);
    await filter(tester, 'exhausted');
    await tester.scrollUntilVisible(find.text('Élève44 Test'), 400,
        scrollable: find.byType(Scrollable).last, maxScrolls: 100);
    await tester.pumpAndSettle();
    expect(f.packages.overviews.skip(1),
        [(PackageAlert.exhausted, 0), (PackageAlert.exhausted, 1), (PackageAlert.exhausted, 2)]);
  });

  testWidgets('panne puis nouvel essai', (tester) async {
    final f = fixture()..packages.failure = networkDown;
    await open(tester, f);
    f.packages.failure = null;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.text('Salma Test'), findsOneWidget);
  });

  for (final (locale, title, label) in [
    ('en', 'Package tracking', 'Used up'),
    ('ar', 'متابعة الباقات', 'مستنفدة'),
  ]) {
    testWidgets('traduit ($locale)', (tester) async {
      await open(tester, fixture(), locale: Locale(locale));
      expect(find.text(title), findsOneWidget);
      expect(find.widgetWithText(ChoiceChip, label), findsOneWidget);
    });
  }
}
