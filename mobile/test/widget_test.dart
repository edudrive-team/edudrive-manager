import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/planning_app.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';

import 'support/planning_fixtures.dart';

void main() {
  testWidgets('Sans session M1, aucun acteur ni écran privé n’est créé', (
    tester,
  ) async {
    final bridge = SessionBridge();
    await tester.pumpWidget(
      EduDrivePlanningApp(
        sessions: bridge,
        compose: (_) => throw StateError('Aucune composition sans session'),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Votre planning vous attend'), findsOneWidget);
    expect(find.text('Réserver une leçon'), findsNothing);
    await tester.pumpWidget(const SizedBox.shrink());
    bridge.dispose();
  });
  testWidgets('La page de connexion accepte la langue arabe et le RTL', (
    tester,
  ) async {
    final bridge = SessionBridge();
    await tester.pumpWidget(
      EduDrivePlanningApp(
        sessions: bridge,
        initialLocale: const Locale('ar'),
        compose: (_) => throw StateError('Pas de session'),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('جدولك في انتظارك'), findsOneWidget);
    final context = tester.element(find.text('جدولك في انتظارك'));
    expect(Directionality.of(context), TextDirection.rtl);
    await tester.pumpWidget(const SizedBox.shrink());
    bridge.dispose();
  });
  testWidgets('Le thème sombre suit les préférences du système', (
    tester,
  ) async {
    tester.platformDispatcher.platformBrightnessTestValue = Brightness.dark;
    addTearDown(tester.platformDispatcher.clearPlatformBrightnessTestValue);
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    expect(
      Theme.of(tester.element(find.text('Bonjour Salma'))).brightness,
      Brightness.dark,
    );
    await tester.pumpWidget(const SizedBox.shrink());
    await tester.pumpAndSettle();
    fixture.bridge.dispose();
  });
}
