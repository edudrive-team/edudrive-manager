import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

LedgerEntry entry(String id, LedgerEntryType type, int delta, DateTime at, {String? reason}) => LedgerEntry(
    id: id, type: type, minutesDelta: delta, lessonId: null, reason: reason, authorId: 'a-1', createdAt: at);

void main() {
  testWidgets('depuis « Mon forfait », l’élève ouvre l’historique, le plus récent en haut', (tester) async {
    final f = M1Fixture()
      ..packages.mine = package()
      ..packages.ledgerEntries = [
        entry('l1', LedgerEntryType.credit, 1200, DateTime(2026, 9, 1)),
        entry('l3', LedgerEntryType.adjust, 60, DateTime(2026, 11, 2), reason: 'Leçon offerte'),
        entry('l2', LedgerEntryType.hold, -90, DateTime(2026, 10, 5)),
      ];
    await tester.pumpWidget(f.app('/packages/mine'));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(find.text('Historique des mouvements'), 200);
    await tester.tap(find.text('Historique des mouvements'));
    await tester.pumpAndSettle();

    expect(find.text('Historique du forfait'), findsOneWidget);
    expect(find.text('Crédit du forfait'), findsOneWidget);
    expect(find.text('+20 h'), findsOneWidget);
    expect(find.text('−1 h 30'), findsOneWidget);
    expect(find.textContaining('Motif : Leçon offerte'), findsOneWidget);
    final y = [for (final id in ['l3', 'l2', 'l1']) tester.getTopLeft(find.byKey(ValueKey('ledger-$id'))).dy];
    expect(y, orderedEquals([...y]..sort()));
    expect(find.textContaining('a-1'), findsNothing, reason: 'pas d’identifiant interne affiché');
  });

  testWidgets('historique vide', (tester) async {
    final f = M1Fixture();
    await tester.pumpWidget(f.app('/packages/mine/ledger'));
    await tester.pumpAndSettle();
    expect(find.text('Aucun mouvement pour ce forfait.'), findsOneWidget);
  });

  testWidgets('réservé à l’élève', (tester) async {
    final f = M1Fixture(role: UserRole.admin);
    await tester.pumpWidget(f.app('/packages/mine/ledger'));
    await tester.pumpAndSettle();
    expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
  });
}
