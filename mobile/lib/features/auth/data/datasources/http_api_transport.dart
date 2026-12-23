import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'dart:math';
import 'dart:typed_data';

import '../../domain/entities/failure.dart';
import 'api_transport.dart';

/// Transport réel avec `dart:io` (Android, iOS), sans bibliothèque supplémentaire.
class HttpApiTransport implements ApiTransport {
  HttpApiTransport({required String baseUrl, HttpClient? client, this.timeout = const Duration(seconds: 20)})
      : _baseUrl = baseUrl.endsWith('/') ? baseUrl.substring(0, baseUrl.length - 1) : baseUrl,
        _client = client ?? HttpClient();

  final String _baseUrl;
  final HttpClient _client;
  final Duration timeout;
  final Random _random = Random.secure();

  @override
  Future<ApiResponse> send(ApiRequest request) async {
    var uri = Uri.parse('$_baseUrl${request.path}');
    if (request.query.isNotEmpty) uri = uri.replace(queryParameters: {...uri.queryParameters, ...request.query});
    try {
      final http = await _client.openUrl(request.method, uri).timeout(timeout);
      http.headers.set(HttpHeaders.acceptHeader, 'application/json');
      request.headers.forEach(http.headers.set);
      if (request.isMultipart) {
        final boundary = 'edudrive-${_random.nextInt(1 << 32).toRadixString(16)}${DateTime.now().microsecondsSinceEpoch}';
        http.headers.set(HttpHeaders.contentTypeHeader, 'multipart/form-data; boundary=$boundary');
        http.add(_multipart(request, boundary));
      } else if (request.json != null) {
        http.headers.set(HttpHeaders.contentTypeHeader, 'application/json; charset=utf-8');
        http.add(utf8.encode(jsonEncode(request.json)));
      }
      final response = await http.close().timeout(timeout);
      final bytes = await response
          .fold<BytesBuilder>(BytesBuilder(copy: false), (b, chunk) => b..add(chunk))
          .timeout(timeout);
      final headers = <String, String>{};
      response.headers.forEach((name, values) => headers[name.toLowerCase()] = values.join(','));
      return ApiResponse(statusCode: response.statusCode, bodyBytes: bytes.takeBytes(), headers: headers);
    } on TimeoutException {
      throw const DomainFailure.network('Le serveur ne répond pas.');
    } on SocketException {
      throw const DomainFailure.network('Serveur injoignable : vérifiez la connexion.');
    } on HttpException catch (e) {
      throw DomainFailure.network('Échange interrompu : ${e.message}');
    }
  }

  static Uint8List _multipart(ApiRequest request, String boundary) {
    final out = BytesBuilder();
    void line(String s) => out.add(utf8.encode('$s\r\n'));
    request.fields.forEach((name, value) {
      line('--$boundary');
      line('Content-Disposition: form-data; name="$name"');
      line('');
      line(value);
    });
    for (final f in request.files) {
      line('--$boundary');
      line('Content-Disposition: form-data; name="${f.field}"; filename="${f.fileName.replaceAll('"', '')}"');
      line('Content-Type: ${f.contentType}');
      line('');
      out.add(f.bytes);
      line('');
    }
    line('--$boundary--');
    return out.takeBytes();
  }
}
