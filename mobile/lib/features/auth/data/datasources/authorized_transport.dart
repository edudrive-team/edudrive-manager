import 'dart:async';

import '../../domain/entities/failure.dart';
import '../../domain/entities/session.dart';
import 'api_transport.dart';
import 'session_store.dart';

/// Ajoute le jeton d'accès et renouvelle la session quand il expire.
///
/// Règle « un seul refresh à la fois » : le refresh token est à usage unique et le serveur
/// ferme TOUTES les sessions s'il est présenté deux fois (vol présumé). Toutes les requêtes
/// qui ont besoin d'un renouvellement attendent donc le même appel, jamais deux en parallèle.
class AuthorizedTransport implements ApiTransport {
  AuthorizedTransport({
    required this._inner,
    required this._store,
    required this._refresh,
    DateTime Function()? clock,
    this._onSessionChanged,
  }) : _clock = clock ?? DateTime.now;

  final ApiTransport _inner;
  final SessionStore _store;
  final Future<Session> Function(String refreshToken) _refresh;
  final DateTime Function() _clock;
  final void Function(Session? session)? _onSessionChanged;

  /// Renouvellement en cours, partagé par toutes les requêtes qui l'attendent.
  Future<Session?>? _refreshing;

  /// Le canal WebSocket et le transport M2 partagent le renouvellement de M1.
  Future<Session?> currentValidSession() async {
    final session = await _store.read();
    if (session == null || !session.expiresSoon(_clock())) return session;
    return _renew(session);
  }

  /// Renouvelle la session enregistrée même si son jeton d'accès est encore valable (déverrouillage
  /// biométrique) ; null sans session ou si le serveur la refuse.
  Future<Session?> renewStoredSession() async {
    final session = await _store.read();
    return session == null ? null : _renew(session);
  }

  @override
  Future<ApiResponse> send(ApiRequest request) => _send(request);

  /// Lie une opération privée à l'instance de session qui l'a initiée.
  Future<ApiResponse> sendForAccount(
    ApiRequest request, {
    required String actorId,
    required bool Function() isCurrent,
  }) async {
    void guard(Session? session) {
      if (!isCurrent() || session?.user.id != actorId) {
        throw const DomainFailure(
          code: 'AUTHENTICATION_REQUIRED',
          message: 'Session fermée.',
          statusCode: 401,
        );
      }
    }
    if (!isCurrent()) guard(null);
    return _send(request, guard: guard);
  }

  Future<ApiResponse> _send(ApiRequest request, {void Function(Session?)? guard}) async {
    var session = await _store.read();
    guard?.call(session);
    if (session != null && session.expiresSoon(_clock())) session = await _renew(session);
    guard?.call(session);
    var response = await _inner.send(_authorize(request, session));
    guard?.call(session);
    if (response.statusCode != 401 || session == null) return response;

    // Une requête 401 ne peut repartir que pour le compte qui l'a commencée.
    final current = await _store.read();
    guard?.call(current);
    if (current == null || current.user.id != session.user.id) return response;
    final fresh = current.accessToken != session.accessToken ? current : await _renew(session);
    guard?.call(fresh);
    if (fresh == null) return response;
    response = await _inner.send(_authorize(request, fresh));
    guard?.call(fresh);
    return response;
  }

  /// Un seul appel de renouvellement à la fois ; null si la session est perdue.
  Future<Session?> _renew(Session stale) => _refreshing ??= _doRenew(stale).whenComplete(() => _refreshing = null);

  Future<Session?> _doRenew(Session stale) async {
    try {
      final session = await _refresh(stale.refreshToken);
      if ((await _store.read())?.refreshToken != stale.refreshToken) return null;
      await _store.write(session);
      _onSessionChanged?.call(session);
      return session;
    } on DomainFailure catch (e) {
      if (e.isNetwork) rethrow; // hors ligne : la session reste, on réessaiera
      if ((await _store.read())?.refreshToken != stale.refreshToken) return null;
      await _store.clear(); // refresh refusé (expiré, révoqué, réutilisé) : reconnexion
      _onSessionChanged?.call(null);
      return null;
    }
  }

  static ApiRequest _authorize(ApiRequest request, Session? session) =>
      session == null ? request : request.withHeader('Authorization', 'Bearer ${session.accessToken}');
}
