import 'dart:typed_data';

import '../../../../core/network/m4_api.dart';
import '../../domain/repositories/m4_repository.dart';

/// Implémente le contrat M4 à l'aide de l'adaptateur HTTP commun.
class HttpM4Repository implements M4Repository {
  const HttpM4Repository(this.api);
  final M4Api api;
  @override
  Future<dynamic> get(String path, [Map<String, String>? query]) =>
      api.get(path, query);
  @override
  Future<dynamic> post(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
    String? key,
  }) => api.post(path, body, query: query, key: key);
  @override
  Future<dynamic> put(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
  }) => api.put(path, body, query: query);
  @override
  Future<dynamic> patch(String path, Map<String, dynamic> body) =>
      api.patch(path, body);
  @override
  Future<Uint8List> download(String path, Map<String, String> query) =>
      api.download(path, query);
}
