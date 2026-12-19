import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/features/planning/presentation/widgets/planning_home.dart';
import 'package:edudrive_mobile/features/booking/presentation/pages/booking_review_page.dart';

import '../../support/planning_fixtures.dart';

Future<void> openRoute(WidgetTester tester, String route) async {
  final context = tester.element(find.byType(PlanningHome));
  Navigator.of(context).pushNamed(route);
  await tester.pumpAndSettle();
}

Future<void> selectResource(
  WidgetTester tester,
  String label,
  String option,
) async {
  final field = find
      .ancestor(
        of: find.text(label),
        matching: find.byType(DropdownButtonFormField<String>),
      )
      .first;
  await tester.ensureVisible(field);
  await tester.tap(field);
  await tester.pumpAndSettle();
  await tester.tap(find.textContaining(option).last);
  await tester.pumpAndSettle();
}

Future<void> tapVisible(WidgetTester tester, Finder finder) async {
  if (finder.evaluate().isEmpty) {
    await tester.scrollUntilVisible(
      finder,
      200,
      scrollable: find.byType(Scrollable).last,
      maxScrolls: 20,
    );
  }
  await tester.ensureVisible(finder);
  await tester.pumpAndSettle();
  await tester.tap(finder);
  await tester.pumpAndSettle();
}

Future<void> disposeApp(WidgetTester tester, PlanningFixture fixture) async {
  await tester.pumpWidget(const SizedBox.shrink());
  await tester.pumpAndSettle();
  fixture.bridge.dispose();
}

void main() {
  testWidgets(
    'Réservation en trois écrans : recherche, récapitulatif et résultat serveur',
    (tester) async {
      final fixture = PlanningFixture();
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/booking/new');
      await selectResource(tester, 'Type de leçon', 'Conduite en ville');
      await selectResource(tester, 'Moniteur', 'Nadia');
      await selectResource(tester, 'Véhicule', 'Clio');
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Rechercher'));
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Choisir'));
      expect(find.byType(BookingReviewPage), findsOneWidget);
      await tapVisible(
        tester,
        find.widgetWithText(FilledButton, 'Confirmer la réservation'),
      );
      expect(fixture.api.createCount, 1);
      expect(find.text('Réservation confirmée par le serveur'), findsOneWidget);
      await disposeApp(tester, fixture);
    },
  );
  testWidgets(
    'Timeout après enregistrement : même réservation lors de la nouvelle tentative',
    (tester) async {
      final fixture = PlanningFixture();
      fixture.api.commitThenTimeout = true;
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/booking/new');
      await selectResource(tester, 'Type de leçon', 'Conduite en ville');
      await selectResource(tester, 'Moniteur', 'Nadia');
      await selectResource(tester, 'Véhicule', 'Clio');
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Rechercher'));
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Choisir'));
      await tapVisible(
        tester,
        find.widgetWithText(FilledButton, 'Confirmer la réservation'),
      );
      expect(find.text('Réservation confirmée par le serveur'), findsNothing);
      expect(fixture.api.createCount, 1);
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Réessayer'));
      final requests = fixture.api.requests
          .where((r) => r.method == 'POST' && r.path == '/api/v1/bookings')
          .toList();
      expect(requests, hasLength(2));
      expect(requests[0].headers, requests[1].headers);
      expect(requests[0].encodedBody, requests[1].encodedBody);
      expect(fixture.api.createCount, 1);
      await disposeApp(tester, fixture);
    },
  );
  testWidgets(
    'L’annulation affiche uniquement le statut retourné par le serveur',
    (tester) async {
      final fixture = PlanningFixture();
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/booking/lessons/$lessonId');
      await tapVisible(tester, find.widgetWithText(OutlinedButton, 'Annuler'));
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
      expect(find.text('Annulée'), findsOneWidget);
      final request = fixture.api.requests.firstWhere(
        (r) => r.path.endsWith('/cancellations'),
      );
      expect(request.body!['expectedVersion'], 0);
      await disposeApp(tester, fixture);
    },
  );
  testWidgets(
    'Conflit de version : aucun rejeu aveugle ni nouvelle clé automatique',
    (tester) async {
      final fixture = PlanningFixture();
      fixture.api.failures['/api/v1/lessons/$lessonId/cancellations'] =
          const ApiFailure(409, 'STALE_VERSION');
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      await openRoute(tester, '/booking/lessons/$lessonId');
      await tapVisible(tester, find.widgetWithText(OutlinedButton, 'Annuler'));
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Confirmer'));
      expect(find.textContaining('Cette ressource a changé'), findsOneWidget);
      expect(find.widgetWithText(FilledButton, 'Réessayer'), findsNothing);
      await tapVisible(tester, find.widgetWithText(TextButton, 'Fermer'));
      await disposeApp(tester, fixture);
    },
  );
  testWidgets('Le calendrier élève ne demande jamais le calendrier d’autrui', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/calendar');
    final requests = fixture.api.requests.where(
      (r) => r.path == '/api/v1/bookings',
    );
    expect(requests.every((r) => r.query['studentId'] == studentId), isTrue);
    expect(find.text('Planning global'), findsNothing);
    await disposeApp(tester, fixture);
  });
  testWidgets('Une route secrétaire est refusée même avec navigation directe', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/booking/types');
    expect(
      find.text('Vous n’avez pas l’autorisation nécessaire.'),
      findsOneWidget,
    );
    expect(find.text('Ajouter un type de leçon'), findsNothing);
    await disposeApp(tester, fixture);
  });
  testWidgets('Déconnexion M1 : la pile de navigation privée disparaît', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/calendar');
    fixture.bridge.disconnect();
    await tester.pumpAndSettle();
    expect(find.text('Votre planning vous attend'), findsOneWidget);
    expect(find.text('Calendrier'), findsNothing);
    await disposeApp(tester, fixture);
  });
  testWidgets('Vue arabe : RTL et grand texte sans débordement', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(430, 932);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 1.8;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final fixture = PlanningFixture(locale: const Locale('ar'));
    await tester.pumpWidget(
      MediaQuery(
        data: const MediaQueryData(textScaler: TextScaler.linear(1.8)),
        child: fixture.app(),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('حجز درس'), findsOneWidget);
    expect(
      Directionality.of(tester.element(find.text('حجز درس'))),
      TextDirection.rtl,
    );
    expect(tester.takeException(), isNull);
    await disposeApp(tester, fixture);
  });
}
