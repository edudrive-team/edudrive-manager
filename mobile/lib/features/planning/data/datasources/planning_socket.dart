import 'dart:async';
import 'dart:collection';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart';

abstract interface class PlanningConnection {
  Stream<dynamic> get messages;
  int? get closeCode;
  Future<void> close();
}

class _IoConnection implements PlanningConnection {
  _IoConnection(this.socket);
  final WebSocket socket;
  @override
  Stream<dynamic> get messages => socket;
  @override
  int? get closeCode => socket.closeCode;
  @override
  Future<void> close() => socket.close();
}

typedef PlanningConnector = Future<PlanningConnection> Function(
  Uri uri,
  Map<String, String> headers,
);
Future<PlanningConnection> connectPlanning(
  Uri uri,
  Map<String, String> headers,
) async => _IoConnection(
  await WebSocket.connect(
    uri.toString(),
    headers: headers,
  ).timeout(const Duration(seconds: 15)),
);

enum PlanningConnectionState {
  disconnected,
  connecting,
  connected,
  retrying,
  blocked,
}

class PlanningRealtime extends ChangeNotifier {
  PlanningRealtime({
    required this.uri,
    required this.headers,
    PlanningConnector? connector,
    this.initialDelay = const Duration(seconds: 1),
    this.debounce = const Duration(milliseconds: 150),
  }) : connector = connector ?? connectPlanning;
  final Uri uri;
  final Future<Map<String, String>> Function() headers;
  final PlanningConnector connector;
  final Duration initialDelay, debounce;
  PlanningConnectionState state = PlanningConnectionState.disconnected;
  int revision = 0, _generation = 0, _attempt = 0;
  bool _active = false, _disposed = false;
  PlanningConnection? _connection;
  StreamSubscription<dynamic>? _subscription;
  Timer? _retry, _refresh;
  final LinkedHashSet<String> _seen = LinkedHashSet();
  void start() {
    if (_active || _disposed) return;
    _active = true;
    _connect(++_generation);
  }

  Future<void> _connect(int generation) async {
    if (!_active || generation != _generation) return;
    state = PlanningConnectionState.connecting;
    notifyListeners();
    try {
      final authentication = await headers();
      if (!_active || generation != _generation) return;
      final connection = await connector(uri, authentication);
      if (!_active || generation != _generation) {
        await connection.close();
        return;
      }
      _connection = connection;
      state = PlanningConnectionState.connected;
      _attempt = 0;
      // Après chaque connexion, la source de vérité est relue par REST.
      revision++;
      notifyListeners();
      _subscription = connection.messages.listen(
        _message,
        onError: (Object error) => _lost(generation, connection),
        onDone: () => _lost(generation, connection),
        cancelOnError: true,
      );
    } catch (_) {
      _schedule(generation);
    }
  }

  void _message(dynamic raw) {
    if (raw is! String || raw.length > 16384) return;
    try {
      final value = jsonDecode(raw);
      if (value is! Map ||
          value['eventId'] is! String ||
          value['entityId'] is! String ||
          value['type'] is! String ||
          value['version'] is! int) {
        return;
      }
      if (!_seen.add(value['eventId'] as String)) return;
      if (_seen.length > 256) _seen.remove(_seen.first);
      _refresh ??= Timer(debounce, () {
        _refresh = null;
        if (!_disposed && _active) {
          revision++;
          notifyListeners();
        }
      });
    } on FormatException {
      /* Une trame invalide ne doit pas casser le calendrier. */
    }
  }

  void _lost(int generation, PlanningConnection connection) {
    if (!_active || generation != _generation || _connection != connection) {
      return;
    }
    _connection = null;
    unawaited(connection.close());
    _subscription?.cancel();
    _subscription = null;
    if (connection.closeCode == 1008) {
      state = PlanningConnectionState.blocked;
      notifyListeners();
      return;
    }
    _schedule(generation);
  }

  void _schedule(int generation) {
    if (!_active || generation != _generation) return;
    state = PlanningConnectionState.retrying;
    notifyListeners();
    _retry?.cancel();
    final factor = 1 << (_attempt++).clamp(0, 5);
    final milliseconds = (initialDelay.inMilliseconds * factor).clamp(1, 30000);
    _retry = Timer(
      Duration(milliseconds: milliseconds),
      () => _connect(generation),
    );
  }

  void stop() {
    _active = false;
    _generation++;
    _retry?.cancel();
    _refresh?.cancel();
    _retry = null;
    _refresh = null;
    _subscription?.cancel();
    _subscription = null;
    _connection?.close();
    _connection = null;
    state = PlanningConnectionState.disconnected;
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    stop();
    super.dispose();
  }
}
