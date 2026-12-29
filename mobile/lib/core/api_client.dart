import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:image_picker/image_picker.dart';

import 'errors/api_failure.dart';
import 'network/api_transport.dart';

class EduDriveApi implements ApiTransport {
  EduDriveApi({
    required String baseUrl,
    this._headers,
    HttpClient? client,
    this.timeout = const Duration(seconds: 20),
  }) : baseUrl = Uri.parse(baseUrl),
       _client = client ?? HttpClient() {
    _client.connectionTimeout = timeout;
  }
  final Uri baseUrl;
  final HttpClient _client;
  final Future<Map<String, String>> Function()? _headers;
  final Duration timeout;
  Duration _serverOffset = Duration.zero;
  @override
  DateTime get serverNow => DateTime.now().toUtc().add(_serverOffset);

  Future<dynamic> get(String path, {Map<String, String>? query}) =>
      request('GET', path, query: query);
  Future<dynamic> post(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? headers,
    Map<String, String>? query,
  }) => request('POST', path, body: body, headers: headers, query: query);
  Future<dynamic> put(
    String path,
    Map<String, dynamic> body, {
    Map<String, String>? query,
  }) => request('PUT', path, body: body, query: query);

  Future<HttpClientResponse> _send(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, String>? headers,
    Map<String, dynamic>? body,
    String? encodedBody,
  }) async {
    HttpClientRequest? outgoing;
    try {
      final uri = baseUrl.replace(
        path: '${baseUrl.path}$path',
        queryParameters: query,
      );
      outgoing = await _client.openUrl(method, uri).timeout(timeout);
      outgoing.followRedirects = false;
      outgoing.headers.set(HttpHeaders.acceptHeader, 'application/json');
      final authentication = await _headers?.call() ?? <String, String>{};
      authentication.forEach(outgoing.headers.set);
      headers?.forEach(outgoing.headers.set);
      if (body != null || encodedBody != null) {
        outgoing.headers.contentType = ContentType.json;
        outgoing.write(encodedBody ?? jsonEncode(body));
      }
      final response = await outgoing.close().timeout(timeout);
      final date = response.headers.value(HttpHeaders.dateHeader);
      if (date != null) {
        try {
          _serverOffset = HttpDate.parse(date)
              .toUtc()
              .difference(DateTime.now().toUtc());
        } on FormatException {
          /* Date serveur facultative. */
        }
      }
      return response;
    } on ApiFailure {
      outgoing?.abort();
      rethrow;
    } on TimeoutException {
      outgoing?.abort();
      throw const ApiFailure(0, 'NETWORK_TIMEOUT');
    } on SocketException {
      outgoing?.abort();
      throw const ApiFailure(0, 'NETWORK_UNAVAILABLE');
    } on HandshakeException {
      outgoing?.abort();
      throw const ApiFailure(0, 'TLS_FAILURE');
    }
  }

  @override
  Future<dynamic> request(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, String>? headers,
    Map<String, dynamic>? body,
    String? encodedBody,
  }) async {
    final response = await _send(
      method,
      path,
      query: query,
      headers: headers,
      body: body,
      encodedBody: encodedBody,
    );
    return _decode(response);
  }

  Future<Uint8List> _read(HttpClientResponse response) async {
    final bytes = BytesBuilder(copy: false);
    try {
      await for (final chunk in response.timeout(timeout)) {
        if (bytes.length + chunk.length > 8 * 1024 * 1024) {
          throw const ApiFailure(502, 'RESPONSE_TOO_LARGE');
        }
        bytes.add(chunk);
      }
    } on TimeoutException {
      throw const ApiFailure(0, 'NETWORK_TIMEOUT');
    } on IOException {
      throw const ApiFailure(0, 'NETWORK_INTERRUPTED');
    }
    return bytes.takeBytes();
  }

  @override
  Future<Uint8List> download(String path, {Map<String, String>? query}) async {
    final response = await _send(
      'GET',
      path,
      query: query,
      headers: {'Accept': 'text/calendar'},
    );
    if (response.statusCode < 200 || response.statusCode >= 300) {
      await _decode(response);
      throw const ApiFailure(502, 'INVALID_RESPONSE');
    }
    return _read(response);
  }

  Future<dynamic> uploadIncidentPhoto(
    String vehicleId,
    String incidentId,
    XFile file,
  ) async {
    final name = file.name.toLowerCase();
    final extension = name.endsWith('.png')
        ? 'png'
        : name.endsWith('.webp')
        ? 'webp'
        : (name.endsWith('.jpg') || name.endsWith('.jpeg'))
        ? 'jpg'
        : '';
    if (extension.isEmpty) {
      throw ArgumentError('Choisissez une image JPEG, PNG ou WebP.');
    }
    final mime = extension == 'jpg' ? 'image/jpeg' : 'image/$extension';
    final boundary = 'EduDrive${DateTime.now().microsecondsSinceEpoch}';
    final uri = baseUrl.replace(
      path: '${baseUrl.path}/api/fleet/vehicles/$vehicleId/photos',
      queryParameters: {'incidentId': incidentId},
    );
    final request = await _client.postUrl(uri);
    (await _headers?.call() ?? <String, String>{}).forEach(request.headers.set);
    request.headers.set(
      HttpHeaders.contentTypeHeader,
      'multipart/form-data; boundary=$boundary',
    );
    request.write(
      '--$boundary\r\nContent-Disposition: form-data; name="file"; filename="incident-photo.$extension"\r\nContent-Type: $mime\r\n\r\n',
    );
    request.add(await file.readAsBytes());
    request.write('\r\n--$boundary--\r\n');
    return _decode(await request.close());
  }

  Future<dynamic> _decode(HttpClientResponse response) async {
    final text = utf8.decode(await _read(response));
    dynamic json;
    try {
      json = text.isEmpty ? null : jsonDecode(text);
    } on FormatException {
      throw ApiFailure(
        response.statusCode >= 400 ? response.statusCode : 502,
        'INVALID_RESPONSE',
      );
    }
    if (response.statusCode < 200 || response.statusCode >= 300) {
      final fields = json is Map && json['fields'] is Map
          ? Map<String, String>.from(json['fields'] as Map)
          : <String, String>{};
      throw ApiFailure(
        response.statusCode,
        json is Map && json['code'] is String
            ? json['code'] as String
            : 'HTTP_ERROR',
        fields: fields,
      );
    }
    return json;
  }

  void close() => _client.close(force: true);
}
