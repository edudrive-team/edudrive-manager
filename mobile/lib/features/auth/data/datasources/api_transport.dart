import 'dart:convert';
import 'dart:typed_data';

import '../../domain/entities/failure.dart';

/// Fichier envoyé en multipart (`file` des pièces justificatives et de la photo).
class UploadFile {
  const UploadFile({required this.field, required this.fileName, required this.contentType, required this.bytes});

  final String field;
  final String fileName;
  final String contentType;
  final Uint8List bytes;
}

/// Requête vers l'API EduDrive, indépendante du client HTTP utilisé.
class ApiRequest {
  const ApiRequest(
    this.method,
    this.path, {
    this.query = const {},
    this.json,
    this.fields = const {},
    this.files = const [],
    this.headers = const {},
  });

  const ApiRequest.get(String path, {Map<String, String> query = const {}}) : this('GET', path, query: query);

  final String method;

  /// Chemin absolu de l'API, ex. `/api/v1/me`.
  final String path;
  final Map<String, String> query;

  /// Corps JSON (Map ou List), ou null.
  final Object? json;

  /// Champs texte d'un envoi multipart (utilisés si [files] n'est pas vide).
  final Map<String, String> fields;
  final List<UploadFile> files;
  final Map<String, String> headers;

  bool get isMultipart => files.isNotEmpty;

  ApiRequest withHeader(String name, String value) => ApiRequest(method, path,
      query: query, json: json, fields: fields, files: files, headers: {...headers, name: value});
}

class ApiResponse {
  const ApiResponse({required this.statusCode, required this.bodyBytes, this.headers = const {}});

  final int statusCode;
  final Uint8List bodyBytes;

  /// En-têtes, noms en minuscules.
  final Map<String, String> headers;

  bool get isSuccess => statusCode >= 200 && statusCode < 300;

  String get text => utf8.decode(bodyBytes, allowMalformed: true);

  Object? get json => bodyBytes.isEmpty ? null : jsonDecode(text);
}

/// Envoi d'une requête. Lève [DomainFailure.network] si le serveur est injoignable ; ne lève
/// pas d'erreur pour un statut HTTP (c'est [ApiCalls] qui traduit les refus).
abstract interface class ApiTransport {
  Future<ApiResponse> send(ApiRequest request);
}

/// Appels typés : statut d'erreur traduit en [DomainFailure] avec le code métier de l'API.
extension ApiCalls on ApiTransport {
  Future<Object?> call(ApiRequest request) async {
    final response = await send(request);
    if (!response.isSuccess) throw failureOf(response);
    return response.json;
  }

  Future<Map<String, dynamic>> callObject(ApiRequest request) async =>
      (await call(request))! as Map<String, dynamic>;

  Future<List<dynamic>> callList(ApiRequest request) async => (await call(request))! as List<dynamic>;

  /// Contenu binaire (pièce, photo, export ZIP).
  Future<ApiResponse> download(ApiRequest request) async {
    final response = await send(request);
    if (!response.isSuccess) throw failureOf(response);
    return response;
  }
}

/// Corps d'erreur de l'API : `{ "code": ..., "message": ..., "fields": {...} }`.
DomainFailure failureOf(ApiResponse response) {
  try {
    final body = response.json;
    if (body is Map<String, dynamic> && body['code'] is String) {
      final fields = body['fields'];
      return DomainFailure(
        code: body['code'] as String,
        message: (body['message'] as String?) ?? 'Erreur ${response.statusCode}',
        statusCode: response.statusCode,
        fields: fields is Map ? fields.map((k, v) => MapEntry('$k', '$v')) : const {},
      );
    }
  } on FormatException {
    // corps non JSON : message générique ci-dessous
  }
  return DomainFailure(
    code: switch (response.statusCode) {
      401 => 'UNAUTHENTICATED',
      403 => 'FORBIDDEN',
      404 => 'NOT_FOUND',
      413 => 'FILE_TOO_LARGE',
      429 => 'TOO_MANY_REQUESTS',
      >= 500 => 'SERVER_ERROR',
      _ => 'HTTP_${response.statusCode}',
    },
    message: 'Erreur ${response.statusCode}',
    statusCode: response.statusCode,
  );
}
