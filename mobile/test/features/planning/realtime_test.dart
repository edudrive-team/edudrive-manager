import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_socket.dart';

import '../../support/planning_fixtures.dart';

Future<void> eventually(bool Function() ready) async {
  for (int i = 0; i < 100; i++) {
    if (ready()) return;
    await Future<void>.delayed(const Duration(milliseconds: 5));
  }
  expect(ready(), isTrue);
}

void main() {
  test(
    'Connexion : authentification réelle injectée et resynchronisation REST',
    () async {
      final connection = FakeConnection();
      Map<String, String>? actual;
      final live = PlanningRealtime(
        uri: Uri.parse('ws://localhost/ws/planning'),
        headers: () async => {'Authorization': 'Bearer M1'},
        connector: (uri, headers) async {
          actual = headers;
          return connection;
        },
      );
      live.start();
      await eventually(() => live.state == PlanningConnectionState.connected);
      expect(actual, {'Authorization': 'Bearer M1'});
      expect(live.revision, 1);
      live.dispose();
    },
  );
  test('Une trame dupliquée ne provoque pas deux actualisations', () async {
    final connection = FakeConnection(),
        live = PlanningRealtime(
          uri: Uri.parse('ws://localhost/ws/planning'),
          headers: () async => {},
          debounce: const Duration(milliseconds: 1),
          connector: (uri, headers) async => connection,
        );
    live.start();
    await eventually(() => live.revision == 1);
    final event = jsonEncode({
      'eventId': 'event',
      'entityId': lessonId,
      'type': 'LessonConfirmed',
      'version': 1,
    });
    connection.controller.add(event);
    connection.controller.add(event);
    await eventually(() => live.revision == 2);
    await Future<void>.delayed(const Duration(milliseconds: 10));
    expect(live.revision, 2);
    live.dispose();
  });
  test('Une trame invalide ne diffuse pas de changement', () async {
    final connection = FakeConnection(),
        live = PlanningRealtime(
          uri: Uri.parse('ws://localhost/ws/planning'),
          headers: () async => {},
          connector: (uri, headers) async => connection,
        );
    live.start();
    await eventually(() => live.revision == 1);
    connection.controller.add('bad JSON');
    connection.controller.add('{}');
    await Future<void>.delayed(const Duration(milliseconds: 10));
    expect(live.revision, 1);
    live.dispose();
  });
  test('Reconnexion progressive et nouveau chargement REST', () async {
    int attempts = 0;
    final connections = <FakeConnection>[];
    final live = PlanningRealtime(
      uri: Uri.parse('ws://localhost/ws/planning'),
      headers: () async => {},
      initialDelay: const Duration(milliseconds: 1),
      connector: (uri, headers) async {
        attempts++;
        if (attempts < 3) throw StateError('réseau');
        final c = FakeConnection();
        connections.add(c);
        return c;
      },
    );
    live.start();
    await eventually(() => live.revision == 1);
    expect(attempts, 3);
    await connections.first.close();
    await eventually(() => live.revision == 2);
    expect(attempts, 4);
    live.dispose();
  });
  test(
    'Une révocation 1008 attend une nouvelle session au lieu de boucler',
    () async {
      int attempts = 0;
      final connection = FakeConnection();
      final live = PlanningRealtime(
        uri: Uri.parse('ws://localhost/ws/planning'),
        headers: () async => {},
        initialDelay: const Duration(milliseconds: 1),
        connector: (uri, headers) async {
          attempts++;
          return connection;
        },
      );
      live.start();
      await eventually(() => live.revision == 1);
      connection.closeCode = 1008;
      await connection.close();
      await eventually(() => live.state == PlanningConnectionState.blocked);
      await Future<void>.delayed(const Duration(milliseconds: 15));
      expect(attempts, 1);
      live.dispose();
    },
  );
  test('Après arrêt, aucune reconnexion ni abonnement actif', () async {
    int attempts = 0;
    final live = PlanningRealtime(
      uri: Uri.parse('ws://localhost/ws/planning'),
      headers: () async => {},
      initialDelay: const Duration(milliseconds: 10),
      connector: (uri, headers) async {
        attempts++;
        throw StateError('hors ligne');
      },
    );
    live.start();
    await eventually(() => attempts == 1);
    live.stop();
    await Future<void>.delayed(const Duration(milliseconds: 20));
    expect(attempts, 1);
    expect(live.state, PlanningConnectionState.disconnected);
    live.dispose();
  });
}
