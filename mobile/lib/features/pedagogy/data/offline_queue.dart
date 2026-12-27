import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../../../core/errors/api_failure.dart';
import '../../../core/network/api_transport.dart';

class OfflineQueue {
  OfflineQueue(String actorId) : key = 'm3_queue_$actorId';

  final String key;
  final storage = const FlutterSecureStorage();

  Future<List<dynamic>> read() async =>
      jsonDecode(await storage.read(key: key) ?? '[]') as List<dynamic>;

  Future<void> add(Map<String, dynamic> body) async {
    await storage.write(
      key: key,
      value: jsonEncode([...await read(), body]),
    );
  }

  Future<int> flush(ApiTransport api) async {
    final left = <dynamic>[];

    for (final body in await read()) {
      try {
        await api.request(
          'POST',
          '/api/v1/pedagogy/assessments',
          body: body as Map<String, dynamic>,
        );
      } on ApiFailure catch (e) {
        if (e.status != 409) left.add(body);
      }
    }

    await storage.write(key: key, value: jsonEncode(left));
    return left.length;
  }
}