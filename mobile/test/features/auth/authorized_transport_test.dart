import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/authorized_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/session.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';

import '../../support/fake_transport.dart';

Session session(String access, {DateTime? expiresAt, String userId = 'u-1'}) => Session(
      accessToken: access,
      refreshToken: 'refresh-$access',
      expiresAt: expiresAt ?? DateTime(2030),
      user: AuthUser(id: userId, firstName: 'S', lastName: 'B', role: UserRole.student),
    );

void main() {
  late InMemorySessionStore store;
  late List<String> refreshCalls;
  late List<Session?> changes;

  setUp(() {
    store = InMemorySessionStore();
    refreshCalls = [];
    changes = [];
  });

  /// Le serveur n'accepte que le jeton « new » ; « old » reçoit 401.
  FakeTransport api() => FakeTransport((r) async {
        await Future<void>.delayed(const Duration(milliseconds: 5));
        return r.headers['Authorization'] == 'Bearer new' ? jsonResponse(200, {'ok': true}) : apiError(401, 'UNAUTHENTICATED');
      });

  AuthorizedTransport transport(FakeTransport inner, {Future<Session> Function(String)? refresh, DateTime? now}) =>
      AuthorizedTransport(
        inner: inner,
        store: store,
        clock: () => now ?? DateTime(2026, 12, 18, 10),
        onSessionChanged: changes.add,
        refresh: refresh ??
            (token) async {
              refreshCalls.add(token);
              await Future<void>.delayed(const Duration(milliseconds: 20));
              return session('new');
            },
      );

  test('un seul refresh pour plusieurs requêtes refusées en même temps', () async {
    await store.write(session('old'));
    final inner = api();
    final t = transport(inner);

    final responses = await Future.wait(List.generate(5, (_) => t.send(const ApiRequest.get('/api/v1/me'))));

    expect(responses.map((r) => r.statusCode), everyElement(200));
    expect(refreshCalls, ['refresh-old'], reason: 'le refresh token est à usage unique');
    expect((await store.read())!.accessToken, 'new');
    expect(changes.length, 1);
  });

  test('jeton bientôt expiré : renouvelé une fois avant l\'envoi', () async {
    await store.write(session('old', expiresAt: DateTime(2026, 12, 18, 10, 0, 10)));
    final inner = api();
    final t = transport(inner);

    await Future.wait([t.send(const ApiRequest.get('/a')), t.send(const ApiRequest.get('/b'))]);

    expect(refreshCalls, hasLength(1));
    expect(inner.requests.map((r) => r.headers['Authorization']), everyElement('Bearer new'));
  });

  test('refresh refusé : session effacée et signalée, la requête reste en 401', () async {
    await store.write(session('old'));
    final t = transport(api(), refresh: (_) async => throw const DomainFailure(code: 'INVALID_REFRESH_TOKEN', message: 'x', statusCode: 401));

    final response = await t.send(const ApiRequest.get('/api/v1/me'));

    expect(response.statusCode, 401);
    expect(await store.read(), isNull);
    expect(changes, [null]);
  });

  test('hors ligne pendant le refresh : la session est gardée pour un nouvel essai', () async {
    await store.write(session('old'));
    final t = transport(api(), refresh: (_) async => throw const DomainFailure.network('coupé'));

    await expectLater(t.send(const ApiRequest.get('/api/v1/me')), throwsA(isA<DomainFailure>()));
    expect((await store.read())!.accessToken, 'old');
    expect(changes, isEmpty);
  });

  test('sans session : la requête part sans jeton et sans refresh', () async {
    final inner = FakeTransport((_) async => jsonResponse(200, {}));
    await transport(inner).send(const ApiRequest.get('/api/v1/school'));
    expect(inner.requests.single.headers.containsKey('Authorization'), isFalse);
    expect(refreshCalls, isEmpty);
  });

  group('améliorations reprises de M2', () {
    test('currentValidSession : session valide rendue telle quelle, sans refresh', () async {
      await store.write(session('old'));
      final t = transport(api());

      expect((await t.currentValidSession())!.accessToken, 'old');
      expect(refreshCalls, isEmpty);
    });

    test('currentValidSession : bientôt expirée, renouvelée une seule fois avec les requêtes', () async {
      await store.write(session('old', expiresAt: DateTime(2026, 12, 18, 10, 0, 10)));
      final t = transport(api());

      final results = await Future.wait([
        t.currentValidSession(),
        t.currentValidSession(),
        t.send(const ApiRequest.get('/api/v1/me')).then((_) => null),
      ]);

      expect(results[0]!.accessToken, 'new');
      expect(results[1]!.accessToken, 'new');
      expect(refreshCalls, hasLength(1), reason: 'WebSocket et HTTP partagent le même refresh');
    });

    test('currentValidSession : null sans session', () async {
      expect(await transport(api()).currentValidSession(), isNull);
    });

    test('401 après changement d\'utilisateur : pas de nouvel essai avec le jeton d\'un autre', () async {
      await store.write(session('old'));
      final inner = FakeTransport((r) async {
        // Pendant la requête, un autre utilisateur se connecte sur l'appareil.
        await store.write(session('other', userId: 'u-2'));
        return apiError(401, 'UNAUTHENTICATED');
      });

      final response = await transport(inner).send(const ApiRequest.get('/api/v1/me'));

      expect(response.statusCode, 401);
      expect(inner.requests, hasLength(1));
      expect(refreshCalls, isEmpty);
      expect((await store.read())!.user.id, 'u-2');
    });

    test('déconnexion pendant un refresh : la session renouvelée n\'est pas réécrite', () async {
      await store.write(session('old'));
      final t = transport(api(), refresh: (token) async {
        refreshCalls.add(token);
        await store.clear(); // l'utilisateur se déconnecte pendant l'appel
        return session('new');
      });

      final response = await t.send(const ApiRequest.get('/api/v1/me'));

      expect(response.statusCode, 401);
      expect(await store.read(), isNull);
      expect(changes, isEmpty);
    });

    test('refresh refusé après une nouvelle connexion : la nouvelle session est conservée', () async {
      await store.write(session('old'));
      final t = transport(api(), refresh: (token) async {
        await store.write(session('fresh-login'));
        throw const DomainFailure(code: 'INVALID_REFRESH_TOKEN', message: 'x', statusCode: 401);
      });

      await t.send(const ApiRequest.get('/api/v1/me'));

      expect((await store.read())!.accessToken, 'fresh-login');
      expect(changes, isEmpty, reason: 'pas de déconnexion annoncée à tort');
    });
  });
}
