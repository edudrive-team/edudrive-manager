import 'dart:typed_data';

import 'api_transport.dart';

/// Accès aux API M4 via le transport partagé.
/// Adaptateur des appels M4 vers le transport réseau partagé.
class M4Api {
  const M4Api(this.transport);
  final ApiTransport transport;

  Future<dynamic> get(String path, [Map<String, String>? query]) =>
      transport.request('GET', path, query: query);
  Future<dynamic> post(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
    String? key,
  }) => transport.request(
    'POST',
    path,
    body: body,
    query: query,
    headers: key == null ? null : {'Idempotency-Key': key},
  );
  Future<dynamic> put(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
  }) => transport.request('PUT', path, body: body, query: query);
  Future<dynamic> patch(String path, Map<String, dynamic> body) =>
      transport.request('PATCH', path, body: body);
  Future<Uint8List> download(String path, Map<String, String> query) =>
      transport.download(path, query: query);

  static String commandKey() =>
      'm4-' + DateTime.now().toUtc().microsecondsSinceEpoch.toString();
}
