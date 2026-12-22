import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import 'planning_fixtures.dart';

/// Entrée de démonstration située hors de lib/, jamais importée par le vrai main.
void main() {
  if (kReleaseMode) {
    throw UnsupportedError(
      'La démonstration est interdite dans un build de production.',
    );
  }
  WidgetsFlutterBinding.ensureInitialized();
  const role = String.fromEnvironment(
    'EDUDRIVE_DEMO_ROLE',
    defaultValue: 'student',
  );
  runApp(PlanningFixture(role: role).app());
}
