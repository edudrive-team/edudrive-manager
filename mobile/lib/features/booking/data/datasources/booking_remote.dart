import '../../../../core/network/api_transport.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/errors/api_failure.dart';

/// Les chemins viennent des controllers Spring, pas d'une convention déduite.
class BookingRemote {
  BookingRemote(this.api);
  final ApiTransport api;
  Future<List<T>> list<T>(
    String path,
    T Function(dynamic) decode, {
    Map<String, String>? query,
  }) async {
    final result = await api.request('GET', path, query: query);
    if (result is! List) throw const ApiFailure(502, 'INVALID_RESPONSE');
    return result.map(decode).toList();
  }

  Future<T> command<T>(
    LogicalCommand command,
    T Function(dynamic) decode,
  ) async => decode(
    await api.request(
      command.method,
      command.path,
      encodedBody: command.encodedBody,
      headers: {'Idempotency-Key': command.key},
    ),
  );
}
