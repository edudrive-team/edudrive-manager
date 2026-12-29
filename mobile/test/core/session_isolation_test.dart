import 'dart:async';
import 'dart:io';

import 'package:edudrive_mobile/core/config/app_config.dart';
import 'package:edudrive_mobile/core/config/m2_wiring.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/authorized_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/session.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_socket.dart';
import 'package:flutter_test/flutter_test.dart';

import '../support/fake_transport.dart';

Session _session(String id) => Session(
  accessToken: id,
  refreshToken: 'refresh-$id',
  expiresAt: DateTime.now().add(const Duration(minutes: 5)),
  user: AuthUser(id: id, firstName: id, lastName: '', role: UserRole.student),
);

MemberSession _member(String id) =>
    MemberSession(actorId: id, displayName: id, studentId: id, permissions: {});

void main() {
  test(
    'Une lecture M2 avec l’identité A ne repart jamais avec le JWT B',
    () async {
      final store = InMemorySessionStore();
      await store.write(_session('A'));
      final waiting = Completer<void>(), release = Completer<void>();
      final inner = FakeTransport((request) async {
        waiting.complete();
        await release.future;
        return apiError(401, 'OLD_TOKEN');
      });
      final authorized = AuthorizedTransport(
        inner: inner,
        store: store,
        refresh: (_) async => throw StateError('Aucun renouvellement pour B'),
      );
      final bridge = SessionBridge(), a = _member('A');
      bridge.connect(a, () async => {'Authorization': 'Bearer A'});
      final scope = composeM2(
        config: AppConfig(apiUrl: 'http://127.0.0.1'),
        bridge: bridge,
        session: a,
        authorized: authorized,
      );
      addTearDown(bridge.dispose);
      addTearDown(scope.dispose);
      final pending = scope.directory.instructors();
      final rejected = expectLater(
        pending,
        throwsA(isA<ApiFailure>().having((e) => e.status, 'status', 401)),
      );
      await waiting.future;
      await store.write(_session('B'));
      // Le stockage M1 peut être à jour avant la notification de SessionBridge.
      release.complete();
      await rejected;
      expect(inner.requests.single.headers['Authorization'], 'Bearer A');
      await expectLater(scope.directory.vehicles(), throwsA(isA<ApiFailure>()));
      expect(inner.requests, hasLength(1));
    },
  );

  test('Une requête HTTP déjà en attente d’en-têtes rejette le changement de compte', () async {
    final server = await HttpServer.bind(InternetAddress.loopbackIPv4, 0);
    addTearDown(() => server.close(force: true));
    final seen = <String?>[];
    server.listen((request) async {
      seen.add(request.headers.value('Authorization'));
      await (request.response..write('[]')).close();
    });
    final auth = AuthorizedTransport(
      inner: FakeTransport((_) async => throw StateError('Inattendu')),
      store: InMemorySessionStore(),
      refresh: (_) async => throw StateError('Inattendu'),
    );
    final pending = Completer<Map<String, String>>(),
        entered = Completer<void>();
    final bridge = SessionBridge(), a = _member('A'), b = _member('B');
    bridge.connect(a, () {
      entered.complete();
      return pending.future;
    });
    addTearDown(bridge.dispose);
    final config = AppConfig(apiUrl: 'http://127.0.0.1:${server.port}');
    final previous = composeM2(
      config: config,
      bridge: bridge,
      session: a,
      authorized: auth,
    );
    addTearDown(previous.dispose);
    final rejected = expectLater(
      previous.booking.types(),
      throwsA(isA<ApiFailure>()),
    );
    await entered.future;
    bridge.disconnect();
    previous.dispose();
    bridge.connect(b, () async => {'Authorization': 'Bearer B'});
    final active = composeM2(
      config: config,
      bridge: bridge,
      session: b,
      authorized: auth,
    );
    addTearDown(active.dispose);
    pending.complete({'Authorization': 'Bearer A'});
    await rejected;
    expect(await active.booking.types(), isEmpty);
    expect(seen, ['Bearer B']);
  });

  test(
    'Un WebSocket abandonné ne démarre pas après la résolution de ses en-têtes',
    () async {
      final pending = Completer<Map<String, String>>();
      var handshakes = 0;
      final realtime = PlanningRealtime(
        uri: Uri.parse('ws://127.0.0.1/ws/planning'),
        headers: () => pending.future,
        connector: (_, _) async {
          handshakes++;
          throw StateError('L’ancienne session a déjà été fermée');
        },
      );
      realtime.start();
      realtime.dispose();
      pending.complete({'Authorization': 'Bearer ancien'});
      await Future<void>.delayed(Duration.zero);
      expect(handshakes, 0);
    },
  );
}
