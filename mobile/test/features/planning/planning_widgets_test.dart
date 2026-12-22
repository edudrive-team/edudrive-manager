import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';

import '../../support/planning_fixtures.dart';
import '../booking/booking_widgets_test.dart'
    show openRoute, tapVisible, disposeApp;

void main() {
  testWidgets('Une offre expirée ne peut pas être acceptée dans l’interface', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    fixture.api.flashItems[0] = flashJson(
      deadline: fixture.api.serverNow.subtract(const Duration(seconds: 1)),
    );
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/flash');
    expect(find.text('Expirée'), findsOneWidget);
    final button = tester.widget<FilledButton>(
      find.widgetWithText(FilledButton, 'Accepter ce créneau'),
    );
    expect(button.onPressed, isNull);
    await disposeApp(tester, fixture);
  });
  testWidgets('Accepter une offre demande un consentement explicite', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/flash');
    await tapVisible(
      tester,
      find.widgetWithText(FilledButton, 'Accepter ce créneau'),
    );
    await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
    expect(
      fixture.api.requests.any((r) => r.path.endsWith('/claims')),
      isFalse,
    );
    await tester.tap(find.byType(CheckboxListTile));
    await tester.pumpAndSettle();
    await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
    expect(fixture.api.requests.any((r) => r.path.endsWith('/claims')), isTrue);
    await disposeApp(tester, fixture);
  });
  testWidgets('Une offre déjà attribuée affiche le refus réel du serveur', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    fixture
            .api
            .failures['/api/v1/planning/flash-slots/${flashJson()['id']}/claims'] =
        const ApiFailure(409, 'FLASH_CLOSED');
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/flash');
    await tapVisible(
      tester,
      find.widgetWithText(FilledButton, 'Accepter ce créneau'),
    );
    await tester.tap(find.byType(CheckboxListTile));
    await tester.pumpAndSettle();
    await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
    expect(
      find.text('Ce créneau est expiré ou a déjà été attribué.'),
      findsOneWidget,
    );
    expect(find.text('Réservation confirmée par le serveur'), findsNothing);
    await disposeApp(tester, fixture);
  });
  testWidgets('Masquer une offre reste local et ne retire pas l’attente', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/flash');
    await tapVisible(
      tester,
      find.widgetWithText(TextButton, 'Masquer pour cette session'),
    );
    expect(fixture.api.requests.where((r) => r.method != 'GET'), isEmpty);
    expect(fixture.api.waitItems.single['status'], 'ACTIVE');
    await disposeApp(tester, fixture);
  });
  testWidgets(
    'Préférences d’attente : avertissement avant perte d’ancienneté',
    (tester) async {
      final fixture = PlanningFixture();
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/planning/waitlist');
      await tapVisible(
        tester,
        find.widgetWithText(TextButton, 'Mes préférences'),
      );
      expect(
        find.textContaining('Votre ancienneté est perdue'),
        findsOneWidget,
      );
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
      final requests = fixture.api.requests
          .where((r) => r.method == 'POST')
          .toList();
      expect(requests, hasLength(2));
      expect(requests.first.path, endsWith('/cancellations'));
      expect(requests.last.path, '/api/v1/planning/waitlist');
      await disposeApp(tester, fixture);
    },
  );
  testWidgets(
    'ICS : téléchargement, partage et absence d’application compatible',
    (tester) async {
      final fixture = PlanningFixture();
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/planning/export');
      await tapVisible(
        tester,
        find.widgetWithText(FilledButton, 'Télécharger'),
      );
      expect(fixture.files.saved, isNotNull);
      await tapVisible(tester, find.widgetWithText(OutlinedButton, 'Partager'));
      expect(fixture.files.shared, 1);
      await tapVisible(
        tester,
        find.widgetWithText(OutlinedButton, 'Ouvrir dans un calendrier'),
      );
      expect(
        find.textContaining('Aucune application compatible'),
        findsOneWidget,
      );
      await disposeApp(tester, fixture);
    },
  );
  testWidgets('Un élève ne reçoit pas de faux nombre de places d’examen', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/exams');
    await tapVisible(tester, find.text('Inscriptions'));
    expect(find.text('Capacité de la session : 5'), findsOneWidget);
    expect(find.textContaining('Places disponibles'), findsNothing);
    expect(fixture.api.requests.last.query['studentId'], studentId);
    await disposeApp(tester, fixture);
  });
  testWidgets(
    'Le secrétaire voit les places provenant des inscriptions autorisées',
    (tester) async {
      final fixture = PlanningFixture(role: 'staff');
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/planning/exams');
      await tapVisible(tester, find.text('Inscriptions'));
      expect(find.text('Places disponibles : 4'), findsOneWidget);
      await disposeApp(tester, fixture);
    },
  );
  testWidgets(
    'Le moniteur lit uniquement ses périodes et peut demander un congé',
    (tester) async {
      final fixture = PlanningFixture(role: 'instructor');
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/planning/periods');
      expect(fixture.api.requests.last.query['instructorId'], instructorId);
      expect(find.text('Disponible'), findsOneWidget);
      await tapVisible(
        tester,
        find.widgetWithText(FilledButton, 'Ajouter une période'),
      );
      await tester.tap(find.byType(DropdownButtonFormField<String>).last);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Congé').last);
      await tester.pumpAndSettle();
      await tester.enterText(
        find.byType(TextFormField),
        'Congé demandé pour le test',
      );
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
      expect(
        fixture.api.requests.any(
          (r) => r.path == '/api/v1/leave-requests' && r.method == 'POST',
        ),
        isTrue,
      );
      await disposeApp(tester, fixture);
    },
  );
  testWidgets('Le secrétaire peut créer un type de leçon', (tester) async {
    final fixture = PlanningFixture(role: 'staff');
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/booking/types');
    await tapVisible(
      tester,
      find.widgetWithText(FilledButton, 'Ajouter un type de leçon'),
    );
    await tester.enterText(find.byType(TextFormField).at(0), 'Manœuvres');
    await tester.enterText(find.byType(TextFormField).at(1), 'B');
    await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
    expect(
      fixture.api.requests.any(
        (r) => r.path == '/api/v1/lesson-types' && r.method == 'POST',
      ),
      isTrue,
    );
    await disposeApp(tester, fixture);
  });
}
