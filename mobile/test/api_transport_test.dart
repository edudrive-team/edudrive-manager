import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/core/api_client.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';

void main() {
  late HttpServer server;
  late EduDriveApi api;
  setUp(() async {
    server = await HttpServer.bind(InternetAddress.loopbackIPv4, 0);
    api = EduDriveApi(
      baseUrl: 'http://127.0.0.1:${server.port}',
      headers: () async => {'Authorization': 'Bearer m1-session'},
    );
  });
  tearDown(() async {
    api.close();
    await server.close(force: true);
  });
  test('HTTP réel local : en-tête M1, query et corps de commande', () async {
    final received = Completer<HttpRequest>();
    String? requestBody;
    server.listen((request) async {
      requestBody = await utf8.decoder.bind(request).join();
      received.complete(request);
      request.response.headers.contentType = ContentType.json;
      request.response.write('{"ok":true}');
      await request.response.close();
    });
    final result = await api.request(
      'POST',
      '/api/v1/bookings',
      query: {'filter': 'a b'},
      headers: {'Idempotency-Key': 'same-key'},
      encodedBody: '{"confirm":true}',
    );
    final request = await received.future;
    expect(request.headers.value('Authorization'), 'Bearer m1-session');
    expect(request.headers.value('X-Actor-Id'), isNull);
    expect(request.headers.value('Idempotency-Key'), 'same-key');
    expect(request.uri.queryParameters['filter'], 'a b');
    expect(requestBody, '{"confirm":true}');
    expect(result, {'ok': true});
  });
  test('HTTP 503 réel local : aucun détail interne n’est exposé', () async {
    server.listen((request) async {
      request.response.statusCode = 503;
      request.response.headers.contentType = ContentType.json;
      request.response.write(
        jsonEncode({
          'code': 'PROVIDER_UNAVAILABLE',
          'message': 'secret SQL interne',
        }),
      );
      await request.response.close();
    });
    await expectLater(
      api.get('/api/v1/lesson-types'),
      throwsA(
        isA<ApiFailure>()
            .having((e) => e.status, 'status', 503)
            .having((e) => e.toString(), 'contenu', isNot(contains('secret'))),
      ),
    );
  });
  test(
    'Téléchargement ICS : octets et authentification sont conservés',
    () async {
      String? accept, authorization;
      server.listen((request) async {
        accept = request.headers.value('Accept');
        authorization = request.headers.value('Authorization');
        request.response.headers.contentType = ContentType(
          'text',
          'calendar',
          charset: 'utf-8',
        );
        request.response.write('BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n');
        await request.response.close();
      });
      final bytes = await api.download('/api/v1/planning/calendar.ics');
      expect(utf8.decode(bytes), 'BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n');
      expect(accept, 'text/calendar');
      expect(authorization, 'Bearer m1-session');
    },
  );
  test('Un JSON invalide est une erreur de contrat lisible', () async {
    server.listen((request) async {
      request.response.write('<html>error</html>');
      await request.response.close();
    });
    await expectLater(
      api.get('/api/v1/bookings'),
      throwsA(isA<ApiFailure>().having((e) => e.status, 'status', 502)),
    );
  });
  test('Un timeout laisse la commande dans un état incertain', () async {
    api.close();
    api = EduDriveApi(
      baseUrl: 'http://127.0.0.1:${server.port}',
      timeout: const Duration(milliseconds: 30),
    );
    server.listen((request) {});
    await expectLater(
      api.get('/api/v1/bookings'),
      throwsA(
        isA<ApiFailure>().having(
          (e) => e.uncertain,
          'résultat incertain',
          isTrue,
        ),
      ),
    );
  });
}
