import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/core/network/api_transport.dart';
import 'package:edudrive_mobile/core/network/m4_api.dart';
import 'package:edudrive_mobile/features/fleet/data/repositories/http_fleet_repository.dart';
import 'package:edudrive_mobile/features/notifications/data/repositories/http_notifications_repository.dart';

/// Transport de test qui mémorise la dernière requête sans appeler le serveur.
class RecordingTransport implements ApiTransport {
  String? method;
  String? path;
  Map<String, String>? query;
  Map<String, String>? headers;
  Map<String, dynamic>? body;
  @override
  DateTime get serverNow => DateTime.utc(2026, 12, 21);
  @override
  Future<dynamic> request(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, String>? headers,
    Map<String, dynamic>? body,
    String? encodedBody,
  }) async {
    this.method = method;
    this.path = path;
    this.query = query;
    this.headers = headers;
    this.body = body;
    return <String, dynamic>{'id': 'example'};
  }

  @override
  Future<Uint8List> download(String path, {Map<String, String>? query}) async =>
      Uint8List(0);
}

/// Vérifie les données transmises par les repositories M4.
void main() {
  test('incident uses the supplied command key', () async {
    final transport = RecordingTransport();
    final fleet = HttpFleetRepository(M4Api(transport));
    await fleet.post('/api/fleet/vehicles/vehicle/incidents', {
      'description': 'Panne',
    }, key: 'command-1');
    expect(transport.method, 'POST');
    expect(transport.headers?['Idempotency-Key'], 'command-1');
    expect(transport.body?['description'], 'Panne');
  });
  test('notification list forwards the selected recipient', () async {
    final transport = RecordingTransport();
    final notifications = HttpNotificationsRepository(M4Api(transport));
    await notifications.get('/api/notifications', {'userId': 'example'});
    expect(transport.method, 'GET');
    expect(transport.query?['userId'], 'example');
  });
}
