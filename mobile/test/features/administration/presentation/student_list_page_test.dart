import 'dart:async';

import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/administration/domain/usecases/administration_usecases.dart';
import 'package:edudrive_mobile/features/administration/presentation/state/student_search_controller.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/paged.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/m1_fakes.dart';

/// Dépôt dont on contrôle l'ordre des réponses.
class _SlowAccounts extends FakeAccounts {
  final pending = <String?, Completer<Paged<StudentAccount>>>{};

  @override
  Future<Paged<StudentAccount>> searchStudents(StudentSearch search) =>
      (pending[search.text] = Completer<Paged<StudentAccount>>()).future;
}

Paged<StudentAccount> _page(List<StudentAccount> items) => Paged(items: items, total: items.length, page: 0, size: 20);

void main() {
  final roster = [
    student('s-1', 'Salma', 'Berrada'),
    student('s-2', 'Youssef', 'Alaoui', status: StudentStatus.suspended),
    student('s-3', 'Imane', 'Tazi', status: StudentStatus.completed),
  ];

  group('contrôleur', () {
    test('une réponse ancienne ne remplace pas une recherche plus récente', () async {
      final accounts = _SlowAccounts();
      final c = StudentSearchController(SearchStudents(accounts));
      final first = c.search(text: 'sa');
      final second = c.search(text: 'salma');
      accounts.pending['salma']!.complete(_page([roster[0]]));
      await second;
      accounts.pending['sa']!.complete(_page(roster));
      await first;
      expect(c.items.map((s) => s.id), ['s-1']);
      expect(c.loading, isFalse);
    });

    test('pagination : la page suivante s’ajoute', () async {
      final accounts = FakeAccounts()
        ..students = [for (var i = 0; i < 5; i++) student('s-$i', 'Élève$i', 'Test')];
      final c = StudentSearchController(SearchStudents(accounts), pageSize: 2);
      await c.search();
      expect(c.items, hasLength(2));
      expect(c.hasMore, isTrue);
      await c.loadMore();
      await c.loadMore();
      expect(c.items.map((s) => s.id), ['s-0', 's-1', 's-2', 's-3', 's-4']);
      expect(c.hasMore, isFalse);
      expect(accounts.searches.map((s) => s.page), [0, 1, 2]);
    });
  });

  testWidgets('la secrétaire liste, recherche et filtre les élèves', (tester) async {
    final f = M1Fixture(role: UserRole.secretary)..accounts.students = roster;
    await tester.pumpWidget(f.app('/admin/students'));
    await tester.pumpAndSettle();

    expect(find.text('3 élèves'), findsOneWidget);
    expect(find.text('Salma Berrada'), findsOneWidget);

    await tester.enterText(find.byType(TextField), 'youssef');
    await tester.pump(const Duration(milliseconds: 450));
    await tester.pumpAndSettle();
    expect(find.text('Youssef Alaoui'), findsOneWidget);
    expect(find.text('Salma Berrada'), findsNothing);
    expect(f.accounts.searches.last.text, 'youssef');

    await tester.enterText(find.byType(TextField), '');
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(ChoiceChip, 'Formation terminée'));
    await tester.pumpAndSettle();
    expect(f.accounts.searches.last.status, StudentStatus.completed);
    expect(find.text('Imane Tazi'), findsOneWidget);
    expect(find.text('1 élève'), findsOneWidget);
  });

  testWidgets('aucun résultat, puis panne réseau avec nouvel essai', (tester) async {
    final f = M1Fixture(role: UserRole.admin)..accounts.failure = networkDown;
    await tester.pumpWidget(f.app('/admin/students'));
    await tester.pumpAndSettle();
    expect(find.text('Connexion impossible. Vérifiez le réseau.'), findsOneWidget);

    f.accounts.failure = null;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.text('Aucun élève inscrit.'), findsOneWidget);
  });

  testWidgets('élève et moniteur n’ont pas accès à la liste', (tester) async {
    for (final role in [UserRole.student, UserRole.instructor]) {
      final f = M1Fixture(role: role)..accounts.students = roster;
      await tester.pumpWidget(f.app('/admin/students'));
      await tester.pumpAndSettle();
      expect(find.text('Cet écran n’est pas disponible pour votre rôle.'), findsOneWidget);
      expect(f.accounts.searches, isEmpty, reason: 'aucun appel pour $role');
      expect(m1MenuPaths(role), isNot(contains('/admin/students')));
    }
    expect(m1MenuPaths(UserRole.secretary), ['/admin/students', '/admin/packages', '/profile']);
  });
}
