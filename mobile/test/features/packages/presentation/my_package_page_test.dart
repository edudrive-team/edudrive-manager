import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/presentation/widgets/m1_widgets.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

void main() {
  test('durées en minutes entières', () {
    expect(formatMinutes(90), '1 h 30');
    expect(formatMinutes(120), '2 h');
    expect(formatMinutes(45), '45 min');
    expect(formatDelta(-90), '−1 h 30');
    expect(formatDelta(60), '+1 h');
  });

  testWidgets('l’élève voit son solde, les retenues, la consommation, l’expiration et l’alerte', (tester) async {
    final f = M1Fixture()..packages.mine = package(held: 90, consumed: 1020);
    await tester.pumpWidget(f.app('/packages/mine'));
    await tester.pumpAndSettle();

    expect(find.text('Mon forfait'), findsOneWidget);
    expect(find.byKey(const Key('available-minutes')), findsOneWidget);
    expect(tester.widget<Text>(find.byKey(const Key('available-minutes'))).data, '1 h 30');
    expect(find.text('Retenues'), findsOneWidget);
    expect(find.text('Consommées'), findsOneWidget);
    expect(find.text('17 h'), findsOneWidget);
    expect(find.text('Expire le 01/03/2027'), findsOneWidget);
    expect(find.textContaining('Solde faible : il vous reste 1 h 30'), findsOneWidget);
  });

  testWidgets('forfait expiré : alerte grave en premier', (tester) async {
    final f = M1Fixture()
      ..packages.mine = package(
          status: PackageStatus.expired, alerts: {PackageAlert.expiringSoon, PackageAlert.expired});
    await tester.pumpWidget(f.app('/packages/mine'));
    await tester.pumpAndSettle();
    final expired = tester.getTopLeft(find.textContaining('a expiré le'));
    final soon = tester.getTopLeft(find.textContaining('expire bientôt'));
    expect(expired.dy, lessThan(soon.dy));
  });

  testWidgets('sans forfait : message vers le secrétariat', (tester) async {
    final f = M1Fixture();
    await tester.pumpWidget(f.app('/packages/mine'));
    await tester.pumpAndSettle();
    expect(find.textContaining('pas encore de forfait'), findsOneWidget);
  });

  testWidgets('réseau coupé puis nouvel essai', (tester) async {
    final f = M1Fixture()..packages.failure = networkDown;
    await tester.pumpWidget(f.app('/packages/mine'));
    await tester.pumpAndSettle();
    expect(find.text('Connexion impossible. Vérifiez le réseau.'), findsOneWidget);

    f.packages
      ..failure = null
      ..mine = package();
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('available-minutes')), findsOneWidget);
  });

  testWidgets('le personnel ne peut pas ouvrir l’espace forfait élève', (tester) async {
    final f = M1Fixture(role: UserRole.secretary)..packages.mine = package();
    await tester.pumpWidget(f.app('/packages/mine'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
    expect(find.byKey(const Key('available-minutes')), findsNothing);
    expect(m1MenuPaths(UserRole.secretary), isNot(contains('/packages/mine')));
    expect(m1MenuPaths(UserRole.student), contains('/packages/mine'));
  });
}
