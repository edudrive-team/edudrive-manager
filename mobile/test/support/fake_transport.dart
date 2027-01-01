import 'dart:convert';
import 'dart:typed_data';

import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';

/// Faux serveur : enregistre les requêtes et répond avec [handler].
class FakeTransport implements ApiTransport {
  FakeTransport(this.handler);

  Future<ApiResponse> Function(ApiRequest request) handler;
  final List<ApiRequest> requests = [];

  @override
  Future<ApiResponse> send(ApiRequest request) {
    requests.add(request);
    return handler(request);
  }
}

ApiResponse jsonResponse(int status, Object? body, {Map<String, String> headers = const {}}) => ApiResponse(
      statusCode: status,
      bodyBytes: body == null ? Uint8List(0) : Uint8List.fromList(utf8.encode(jsonEncode(body))),
      headers: {'content-type': 'application/json', ...headers},
    );

ApiResponse apiError(int status, String code, [String message = 'refus']) =>
    jsonResponse(status, {'code': code, 'message': message, 'fields': <String, String>{}});

Map<String, dynamic> sessionJson(String access, String refresh, {String role = 'STUDENT', List<String>? permissions}) => {
      'tokenType': 'Bearer',
      'accessToken': access,
      'expiresIn': 900,
      'refreshToken': refresh,
      'user': {'id': 'u-1', 'firstName': 'Salma', 'lastName': 'Berrada', 'role': role, 'permissions': ?permissions},
    };
