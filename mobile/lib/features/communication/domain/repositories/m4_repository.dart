import 'dart:typed_data';

/// Opérations nécessaires aux fonctionnalités de gestion.
abstract interface class M4Repository {
  Future<dynamic> get(String path, [Map<String, String>? query]);
  Future<dynamic> post(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
    String? key,
  });
  Future<dynamic> put(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
  });
  Future<dynamic> patch(String path, Map<String, dynamic> body);
  Future<Uint8List> download(String path, Map<String, String> query);
}
