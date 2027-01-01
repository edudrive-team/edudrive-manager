import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';
import 'student_detail_page_test.dart' show tall;

void main() {
  late M1Fixture f;

  Future<void> open(WidgetTester tester, {Map<String, List<String>> blockers = const {}}) async {
    tall(tester);
    f = M1Fixture(role: UserRole.admin)
      ..privacy.pending = [erasure('e-1', 'Salma', 'Berrada')]
      ..privacy.blockers['e-1'] = blockers;
    await tester.pumpWidget(f.app('/admin/erasure-requests'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Salma Berrada'));
    await tester.pumpAndSettle();
  }

  final approve = find.byKey(const Key('erasure-approve')), reject = find.byKey(const Key('erasure-reject'));

  testWidgets('approuver exige de confirmer que c’est définitif', (tester) async {
    await open(tester);
    expect(find.textContaining('déménagement'), findsOneWidget);
    await tester.tap(approve);
    await tester.pumpAndSettle();
    expect(f.privacy.approved, isEmpty);

    await tester.tap(find.byType(Checkbox));
    await tester.pumpAndSettle();
    await tester.tap(approve);
    await tester.pumpAndSettle();
    expect(f.privacy.approved, ['e-1']);
    expect(find.text('Données effacées.'), findsOneWidget);
    expect(find.text('Aucune demande en attente.'), findsOneWidget);
  });

  testWidgets('empêchement : affiché, approbation impossible, refus possible avec motif', (tester) async {
    await open(tester, blockers: {
      'PLANNING': ['Leçon à venir le 05/01'],
    });
    expect(find.text('• Leçon à venir le 05/01'), findsOneWidget);
    expect(approve, findsNothing);

    await tester.tap(reject);
    await tester.pumpAndSettle();
    expect(find.text('Motif obligatoire.'), findsOneWidget);
    await tester.enterText(find.byType(TextFormField), ' Leçon prévue ');
    await tester.tap(reject);
    await tester.pumpAndSettle();
    expect(f.privacy.rejected, [('e-1', 'Leçon prévue')]);
    expect(find.text('Demande refusée.'), findsOneWidget);
  });

  testWidgets('refus du serveur : message dans la fenêtre, rien n’est fermé', (tester) async {
    await open(tester);
    f.privacy.nextFailure = const DomainFailure(
        code: 'ERASURE_ALREADY_DECIDED', message: 'Demande déjà traitée.', statusCode: 409);
    await tester.tap(find.byType(Checkbox));
    await tester.pumpAndSettle();
    await tester.tap(approve);
    await tester.pumpAndSettle();
    expect(find.text('Demande déjà traitée.'), findsOneWidget);
    expect(f.privacy.approved, isEmpty);
    await tester.tap(find.text('Annuler'));
    await tester.pumpAndSettle();
    expect(find.text('Salma Berrada'), findsOneWidget);
  });
}
