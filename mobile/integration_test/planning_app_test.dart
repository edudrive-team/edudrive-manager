import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';
import 'package:edudrive_mobile/core/api_client.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/native_calendar_files.dart';

import '../test/support/planning_fixtures.dart';
import '../test/features/booking/booking_widgets_test.dart'
    show openRoute, selectResource, tapVisible, disposeApp;

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();
  testWidgets(
    'Android · parcours élève simulé en trois écrans et moins d’une minute',
    (tester) async {
      final fixture = PlanningFixture();
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      final watch = Stopwatch()..start();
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
      watch.stop();
      expect(fixture.api.createCount, 1);
      expect(
        watch.elapsed,
        lessThan(const Duration(minutes: 1)),
        reason: 'Parcours automatisé avec API simulée',
      );
      // La mesure réelle est également inscrite dans la sortie de l’essai.
      debugPrint('EDUDRIVE_BOOKING_SIMULATED_MS=${watch.elapsedMilliseconds}');
      await disposeApp(tester, fixture);
    },
  );
  testWidgets('Android · calendrier et attente avec réponses simulées', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/calendar');
    expect(find.text('Conduite en ville'), findsOneWidget);
    Navigator.of(tester.element(find.text('Conduite en ville'))).pop();
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/waitlist');
    expect(find.text('Active'), findsOneWidget);
    await disposeApp(tester, fixture);
  });
  testWidgets('Android · espace moniteur et congés simulés', (tester) async {
    final fixture = PlanningFixture(role: 'instructor');
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/periods');
    expect(find.text('Disponible'), findsOneWidget);
    expect(fixture.api.requests.last.query['instructorId'], instructorId);
    await disposeApp(tester, fixture);
  });
  testWidgets('Android · espace secrétaire et sessions simulées', (
    tester,
  ) async {
    final fixture = PlanningFixture(role: 'staff');
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/exams');
    expect(find.text('Planifier une session'), findsOneWidget);
    await tapVisible(tester, find.text('Inscriptions'));
    expect(find.text('Places disponibles : 4'), findsOneWidget);
    await disposeApp(tester, fixture);
  });
  testWidgets('Android · arabe RTL et refus d’une route privée', (
    tester,
  ) async {
    final fixture = PlanningFixture(locale: const Locale('ar'));
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    expect(
      Directionality.of(tester.element(find.text('حجز درس'))),
      TextDirection.rtl,
    );
    await openRoute(tester, '/booking/types');
    expect(find.text('ليست لديك الصلاحية المطلوبة.'), findsOneWidget);
    await disposeApp(tester, fixture);
  });
  testWidgets(
    'Android · plugin natif de fichier ICS sans permission de stockage',
    (tester) async {
      final files = NativeCalendarFiles();
      final handle = await files.save(
        Uint8List.fromList(
          utf8.encode('BEGIN:VCALENDAR\r\nVERSION:2.0\r\nEND:VCALENDAR\r\n'),
        ),
      );
      expect(await File(handle).exists(), isTrue);
      expect(await File(handle).readAsString(), contains('BEGIN:VCALENDAR'));
      await File(handle).delete();
    },
  );
  testWidgets(
    'Android · Spring Boot réel refuse les opérations sans fournisseur M1',
    (tester) async {
      const base = String.fromEnvironment(
        'EDUDRIVE_BACKEND_TEST_URL',
        defaultValue: 'http://10.0.2.2:18080',
      );
      final api = EduDriveApi(baseUrl: base);
      try {
        final description = await api.get('/v3/api-docs');
        expect(
          (description as Map)['paths'],
          contains('/api/v1/planning/calendar.ics'),
        );
        await expectLater(
          api.get('/api/v1/planning/waitlist'),
          throwsA(
            isA<ApiFailure>()
                .having((e) => e.status, 'status', 503)
                .having((e) => e.code, 'code', 'PROVIDER_UNAVAILABLE'),
          ),
        );
      } finally {
        api.close();
      }
    },
  );
}
