import 'package:flutter/foundation.dart';

/// M1 fournit l'identité vérifiée, les permissions et les en-têtes de sa session réelle.
class MemberSession {
  MemberSession({
    required this.actorId,
    required this.displayName,
    required Set<String> permissions,
    this.studentId,
    this.instructorId,
  }) : permissions = Set.unmodifiable(permissions);
  final String actorId;
  final String displayName;
  final String? studentId;
  final String? instructorId;
  final Set<String> permissions;
  bool can(String permission) => permissions.contains(permission);
}

class SessionBridge extends ChangeNotifier {
  MemberSession? _session;
  Future<Map<String, String>> Function()? _headers;
  MemberSession? get session => _session;

  void connect(
    MemberSession session,
    Future<Map<String, String>> Function() headers,
  ) {
    _session = session;
    _headers = headers;
    notifyListeners();
  }

  void disconnect() {
    _session = null;
    _headers = null;
    notifyListeners();
  }

  Future<Map<String, String>> headers() async {
    if (_session == null || _headers == null) return {};
    return Map.unmodifiable(await _headers!());
  }
}
