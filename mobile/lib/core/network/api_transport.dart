import 'dart:typed_data';

abstract interface class ApiTransport {
  Future<dynamic> request(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, String>? headers,
    Map<String, dynamic>? body,
    String? encodedBody,
  });
  Future<Uint8List> download(String path, {Map<String, String>? query});
  DateTime get serverNow;
}
