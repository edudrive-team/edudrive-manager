import 'dart:convert';
import 'dart:math';

String newCommandId() {
  final random = Random.secure();
  final bytes = List.generate(16, (_) => random.nextInt(256));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  final hex = bytes.map((b) => b.toRadixString(16).padLeft(2, '0')).join();
  return '${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}';
}

/// Le JSON est figé avec la clé. Une nouvelle tentative réutilise exactement les mêmes octets.
class LogicalCommand {
  LogicalCommand({
    required this.path,
    required Map<String, dynamic> body,
    this.method = 'POST',
    String? key,
  }) : key = key ?? newCommandId(),
       encodedBody = jsonEncode(body);
  final String path;
  final String method;
  final String key;
  final String encodedBody;
  Map<String, dynamic> get body =>
      jsonDecode(encodedBody) as Map<String, dynamic>;
}
