import 'dart:convert';
import 'dart:io';
import 'package:image_picker/image_picker.dart';

/// Shared HTTP client used by Flutter features to call the EduDrive API and decode responses.
class EduDriveApi {
  EduDriveApi({required String baseUrl}) : baseUrl = Uri.parse(baseUrl);
  final Uri baseUrl;
  final HttpClient _client = HttpClient();

  /// Sends a JSON GET request and decodes the API response.

  Future<dynamic> get(String path, {Map<String, String>? query}) async {
    final uri = baseUrl.replace(path: '${baseUrl.path}$path', queryParameters: query);
    final request = await _client.getUrl(uri);
    request.headers.set(HttpHeaders.acceptHeader, 'application/json');
    return _decode(await request.close());
  }

  /// Sends a JSON POST request with optional query parameters and headers.

  Future<dynamic> post(String path, Map<String, dynamic> body,
      {Map<String, String>? headers, Map<String, String>? query}) async {
    final uri = baseUrl.replace(path: '${baseUrl.path}$path', queryParameters: query);
    final request = await _client.postUrl(uri);
    request.headers.contentType = ContentType.json;
    headers?.forEach(request.headers.set);
    request.write(jsonEncode(body));
    return _decode(await request.close());
  }

  /// Sends a JSON PUT request with optional query parameters.

  Future<dynamic> put(String path, Map<String, dynamic> body,
      {Map<String, String>? query}) async {
    final uri = baseUrl.replace(path: '${baseUrl.path}$path', queryParameters: query);
    final request = await _client.putUrl(uri);
    request.headers.contentType = ContentType.json;
    request.write(jsonEncode(body));
    return _decode(await request.close());
  }

  Future<dynamic> uploadIncidentPhoto(String vehicleId, String incidentId, XFile file) async {
    final name = file.name.toLowerCase();
    final extension = name.endsWith('.png') ? 'png' : name.endsWith('.webp') ? 'webp' :
        (name.endsWith('.jpg') || name.endsWith('.jpeg')) ? 'jpg' : '';
    if (extension.isEmpty) throw ArgumentError('Choisissez une image JPEG, PNG ou WebP.');
    final mime = extension == 'jpg' ? 'image/jpeg' : 'image/$extension';
    final boundary = 'EduDrive${DateTime.now().microsecondsSinceEpoch}';
    final uri = baseUrl.replace(path: '${baseUrl.path}/api/fleet/vehicles/$vehicleId/photos', queryParameters: {'incidentId': incidentId});
    final request = await _client.postUrl(uri);
    request.headers.set(HttpHeaders.contentTypeHeader, 'multipart/form-data; boundary=$boundary');
    request.write('--$boundary\r\nContent-Disposition: form-data; name="file"; filename="incident-photo.$extension"\r\nContent-Type: $mime\r\n\r\n');
    request.add(await file.readAsBytes());
    request.write('\r\n--$boundary--\r\n');
    return _decode(await request.close());
  }

  Future<dynamic> _decode(HttpClientResponse response) async {
    final text = await response.transform(utf8.decoder).join();
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw HttpException('API ${response.statusCode}: $text');
    }
    return text.isEmpty ? null : jsonDecode(text);
  }
}
