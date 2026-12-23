import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/http_api_transport.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:flutter_test/flutter_test.dart';

/// Transport réel contre un petit serveur HTTP local.
void main() {
  late HttpServer server;
  late HttpApiTransport transport;
  late Future<void> Function(HttpRequest request) handle;

  setUp(() async {
    server = await HttpServer.bind(InternetAddress.loopbackIPv4, 0);
    server.listen((r) => handle(r));
    transport = HttpApiTransport(baseUrl: 'http://127.0.0.1:${server.port}/');
  });

  tearDown(() => server.close(force: true));

  test('JSON : chemin, paramètres, en-têtes et corps transmis', () async {
    late Map<String, Object?> seen;
    handle = (r) async {
      seen = {
        'path': r.uri.path,
        'q': r.uri.queryParameters['q'],
        'auth': r.headers.value('authorization'),
        'type': r.headers.contentType?.mimeType,
        'body': jsonDecode(await utf8.decodeStream(r)),
      };
      r.response
        ..statusCode = 201
        ..headers.contentType = ContentType.json
        ..write(jsonEncode({'id': 'x', 'nom': 'Élève'}));
      await r.response.close();
    };

    final json = await transport.callObject(const ApiRequest('POST', '/api/v1/admin/students',
        query: {'q': 'ben abbou'}, json: {'firstName': 'Inès'}, headers: {'Authorization': 'Bearer t'}));

    expect(json['nom'], 'Élève');
    expect(seen, {
      'path': '/api/v1/admin/students',
      'q': 'ben abbou',
      'auth': 'Bearer t',
      'type': 'application/json',
      'body': {'firstName': 'Inès'},
    });
  });

  test('multipart : champs et fichier reçus intacts', () async {
    late String body;
    late String? contentType;
    handle = (r) async {
      contentType = r.headers.value('content-type');
      body = latin1.decode(await r.expand((c) => c).toList());
      r.response.statusCode = 204;
      await r.response.close();
    };

    await transport.call(ApiRequest('POST', '/api/v1/me/documents', fields: {
      'type': 'MEDICAL_CERTIFICATE',
      'expiresOn': '2027-06-30'
    }, files: [
      UploadFile(field: 'file', fileName: 'certif.pdf', contentType: 'application/pdf', bytes: Uint8List.fromList([0x25, 0x50, 0x44, 0x46, 0x00, 0xff]))
    ]));

    expect(contentType, startsWith('multipart/form-data; boundary='));
    expect(body, contains('name="type"\r\n\r\nMEDICAL_CERTIFICATE\r\n'));
    expect(body, contains('name="expiresOn"\r\n\r\n2027-06-30\r\n'));
    expect(body, contains('name="file"; filename="certif.pdf"\r\nContent-Type: application/pdf\r\n\r\n%PDF\x00\xff\r\n'));
  });

  test('erreur de l\'API : code métier, message et champs', () async {
    handle = (r) async {
      r.response
        ..statusCode = 409
        ..headers.contentType = ContentType.json
        ..write(jsonEncode({'code': 'STALE_VERSION', 'message': 'Modifié entre-temps.', 'fields': {'expectedVersion': 'périmée'}}));
      await r.response.close();
    };

    expect(
        () => transport.call(const ApiRequest('PUT', '/api/v1/me')),
        throwsA(isA<DomainFailure>()
            .having((f) => f.code, 'code', 'STALE_VERSION')
            .having((f) => f.isConflict, '409', isTrue)
            .having((f) => f.fields['expectedVersion'], 'champ', 'périmée')));
  });

  test('serveur injoignable : échec réseau', () async {
    final port = server.port;
    await server.close(force: true);
    final offline = HttpApiTransport(baseUrl: 'http://127.0.0.1:$port', timeout: const Duration(seconds: 2));
    expect(() => offline.call(const ApiRequest.get('/api/v1/school')),
        throwsA(isA<DomainFailure>().having((f) => f.isNetwork, 'réseau', isTrue)));
  });
}
