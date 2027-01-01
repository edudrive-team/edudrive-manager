import 'package:edudrive_mobile/core/config/m1_wiring.dart';
import 'package:edudrive_mobile/core/config/m2_dependencies.dart';
import 'package:edudrive_mobile/core/config/school_time.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/biometric_preferences.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/admin_permission.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/login_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/state/biometric_controller.dart';
import 'package:edudrive_mobile/features/booking/data/datasources/booking_remote.dart';
import 'package:edudrive_mobile/features/booking/data/repositories/http_booking_repository.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_remote.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_socket.dart';
import 'package:edudrive_mobile/features/planning/data/repositories/http_planning_repository.dart';
import 'package:edudrive_mobile/planning_app.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'support/auth_app.dart' show field, submit;
import 'support/fake_transport.dart';
import 'support/m1_fakes.dart' show FakeAuthenticator;
import 'support/planning_fixtures.dart';

const prompt = (title: 'titre', reason: 'raison', cancel: 'annuler');

void main() {
  late SessionBridge bridge;
  late InMemorySessionStore store;
  late FakeTransport server;
  late M1Wiring m1;
  var role = 'STUDENT';

  setUp(() {
    bridge = SessionBridge();
    store = InMemorySessionStore();
    server = FakeTransport(
      (r) async => switch (r.path) {
        '/api/v1/auth/login' => jsonResponse(
          200,
          sessionJson('a1', 'r1', role: role),
        ),
        '/api/v1/auth/refresh' => jsonResponse(
          200,
          sessionJson('a2', 'r2', role: role),
        ),
        '/api/v1/auth/logout' => jsonResponse(204, null),
        _ => apiError(404, 'NOT_FOUND'),
      },
    );
    m1 = M1Wiring(http: server, store: store, bridge: bridge);
  });
  tearDown(() => m1.dispose());

  Future<void> login() => m1.auth
      .login(identifier: 'x', password: 'y')
      .then((_) => pumpEventQueue());

  test('connexion, renouvellement silencieux, puis déconnexion', () async {
    var notified = 0;
    bridge.addListener(() => notified++);
    role = 'STUDENT';
    await login();
    expect(bridge.session!.studentId, 'u-1');
    expect(await bridge.headers(), {'Authorization': 'Bearer a1'});

    var first = true;
    server.handler = (r) async {
      if (r.path == '/api/v1/auth/refresh') {
        return jsonResponse(200, sessionJson('a2', 'r2'));
      }
      if (first) {
        first = false;
        return apiError(401, 'UNAUTHENTICATED');
      }
      return jsonResponse(204, null);
    };
    await m1.authorized.send(server.requests.first);
    await pumpEventQueue();
    expect(await bridge.headers(), {'Authorization': 'Bearer a2'});
    expect(
      notified,
      1,
      reason: 'un renouvellement ne ferme pas l’écran en cours',
    );

    await m1.logout();
    await pumpEventQueue();
    expect(bridge.session, isNull);
    expect(await store.read(), isNull);
  });

  test(
    'droit retiré au rôle : les écrans le suivent au renouvellement suivant',
    () async {
      server.handler = (r) async => switch (r.path) {
        '/api/v1/auth/login' => jsonResponse(
          200,
          sessionJson(
            'a1',
            'r1',
            role: 'SECRETARY',
            permissions: ['STUDENT_READ', 'INCONNU'],
          ),
        ),
        '/api/v1/auth/refresh' => jsonResponse(
          200,
          sessionJson('a2', 'r2', role: 'SECRETARY', permissions: []),
        ),
        _ => apiError(401, 'UNAUTHENTICATED'),
      };
      await login();
      expect(m1.compose().permissions, {AdminPermission.studentRead});
      expect((await store.read())!.user.permissions, {
        AdminPermission.studentRead,
      });

      var notified = 0;
      bridge.addListener(() => notified++);
      await m1.authorized.renewStoredSession();
      await pumpEventQueue();
      expect(m1.compose().permissions, isEmpty);
      expect(notified, 1);
    },
  );

  test(
    'mot de passe changé : session locale fermée, comme celles du serveur',
    () async {
      final handler = server.handler;
      server.handler = (r) async => r.path == '/api/v1/me/password'
          ? jsonResponse(204, null)
          : handler(r);
      await login();
      await m1.compose().changePassword(
        currentPassword: 'Conduite#2026',
        newPassword: 'Nouveau#2027',
      );
      await pumpEventQueue();
      final sent = server.requests.firstWhere(
        (r) => r.path == '/api/v1/me/password',
      );
      expect(sent.method, 'PUT');
      expect(sent.json, {
        'currentPassword': 'Conduite#2026',
        'newPassword': 'Nouveau#2027',
      });
      expect(bridge.session, isNull);
      expect(await store.read(), isNull);
    },
  );

  test('session restaurée au démarrage', () async {
    await login();
    final other = SessionBridge();
    final again = M1Wiring(http: server, store: store, bridge: other);
    addTearDown(again.dispose);
    await again.restore();
    expect(other.session!.displayName, 'Salma Berrada');
  });

  group('déverrouillage biométrique', () {
    late FakeAuthenticator finger;
    late InMemoryBiometricPreferences choice;

    /// Application relancée sur le même appareil (même coffre).
    Future<(M1Wiring, SessionBridge)> relaunch() async {
      final other = SessionBridge();
      final again = M1Wiring(
        http: server,
        store: store,
        bridge: other,
        authenticator: finger,
        biometricPreferences: choice,
      );
      addTearDown(again.dispose);
      await again.restore();
      await pumpEventQueue();
      return (again, other);
    }

    setUp(() {
      finger = FakeAuthenticator();
      choice = InMemoryBiometricPreferences();
      role = 'STUDENT';
    });

    test('activé : session fermée au lancement, puis /auth/refresh après l’empreinte', () async {
      await login();
      choice.enabled = 'u-1';
      server.requests.clear();
      final (again, other) = await relaunch();
      expect(other.session, isNull);
      expect(again.biometrics.locked, isTrue);
      expect(server.requests, isEmpty);

      expect(await again.biometrics.unlock(prompt), isTrue);
      await pumpEventQueue();
      expect(server.requests.single.path, '/api/v1/auth/refresh');
      expect(server.requests.single.json, {
        'refreshToken': 'r1',
      }, reason: 'rien de biométrique dans la requête');
      expect(other.session!.actorId, 'u-1');
      expect((await store.read())!.refreshToken, 'r2');
      expect(again.biometrics.offering, isFalse);
    });

    test('annulé : session toujours fermée, aucun appel au serveur', () async {
      await login();
      choice.enabled = 'u-1';
      finger.accept = false;
      server.requests.clear();
      final (again, other) = await relaunch();
      expect(await again.biometrics.unlock(prompt), isFalse);
      await pumpEventQueue();
      expect(other.session, isNull);
      expect(server.requests, isEmpty);
    });

    test('refresh refusé : session effacée', () async {
      await login();
      choice.enabled = 'u-1';
      server.handler = (_) async => apiError(401, 'INVALID_REFRESH_TOKEN');
      final (again, other) = await relaunch();
      expect(await again.biometrics.unlock(prompt), isFalse);
      await pumpEventQueue();
      expect(again.biometrics.failure, UnlockFailure.sessionExpired);
      expect(other.session, isNull);
      expect(await store.read(), isNull);
    });

    test('proposé après une connexion, pas après une restauration ; désactivé à la déconnexion', () async {
      final (again, _) = await relaunch();
      await again.auth.login(identifier: 'x', password: 'y');
      await pumpEventQueue();
      expect(again.biometrics.offering, isTrue);

      final (restored, _) = await relaunch();
      expect(restored.biometrics.offering, isFalse);

      expect(await again.biometrics.enable(prompt), isTrue);
      expect(choice.enabled, 'u-1');
      await again.logout();
      await pumpEventQueue();
      expect(choice.enabled, isNull);
      expect(await store.read(), isNull);
    });
  });

  test('refresh refusé : retour à la connexion', () async {
    await login();
    server.handler = (_) async => apiError(401, 'INVALID_REFRESH_TOKEN');
    await m1.authorized.send(server.requests.first);
    await pumpEventQueue();
    expect(bridge.session, isNull);
    await expectLater(bridge.headers(), completion(isEmpty));
  });

  test(
    'droits de M2 selon le rôle (conversion de integration/m2-final)',
    () async {
      const common = {'VIEW_TYPES', 'VIEW_LESSON', 'VIEW_CALENDAR'};
      const booking = {
        'REQUEST_LESSON',
        'CONFIRM_LESSON',
        'CANCEL_LESSON',
        'RESCHEDULE_LESSON',
      };
      const teaching = {
        'RUN_LESSON',
        'DECLARE_ABSENCE',
        'MANAGE_AVAILABILITY',
        'REQUEST_LEAVE',
      };
      const office = {
        'MANAGE_TYPES',
        'SCHEDULE_LESSON',
        'ARBITRATE',
        'OVERRIDE_BALANCE',
        'APPROVE_LEAVE',
        'VIEW_GLOBAL_CALENDAR',
      };
      for (final (name, permissions, studentId, instructorId) in [
        ('STUDENT', {...common, ...booking}, 'u-1', null),
        ('INSTRUCTOR', {...common, ...teaching}, null, 'u-1'),
        (
          'SECRETARY',
          {...common, ...booking, ...teaching, ...office},
          null,
          null,
        ),
        ('ADMIN', {...common, ...booking, ...teaching, ...office}, null, null),
      ]) {
        role = name;
        await login();
        final session = bridge.session!;
        expect(session.permissions, permissions, reason: name);
        expect(session.studentId, studentId, reason: name);
        expect(session.instructorId, instructorId, reason: name);
      }
    },
  );

  for (final (name, sections) in [
    ('STUDENT', ['home', 'planning', 'learn', 'messages', 'profile']),
    ('INSTRUCTOR', ['home', 'planning', 'sessions', 'students', 'profile']),
    ('SECRETARY', ['home', 'files', 'planning', 'packages', 'manage']),
    ('ADMIN', ['pilot', 'accounts', 'fleet', 'reports', 'manage']),
  ]) {
    testWidgets(
      'application complète, $name : connexion, navigation par rôle et déconnexion',
      (tester) async {
        tester.view.physicalSize = const Size(430, 950);
        tester.view.devicePixelRatio = 1;
        addTearDown(tester.view.reset);
        role = name;
        final api = FakePlanningApi();
        await tester.pumpWidget(
          EduDrivePlanningApp(
            sessions: bridge,
            signIn: (_, languages) =>
                LoginPage(auth: m1.auth, actions: [languages]),
            composeM1: m1.compose,
            onSignOut: m1.logout.call,
            compose: (session) => M2Dependencies(
              booking: HttpBookingRepository(BookingRemote(api)),
              planning: HttpPlanningRepository(PlanningRemote(api)),
              directory: FakeDirectory(),
              session: session,
              time: SchoolTime(),
              api: api,
              files: FakeCalendarFiles(),
              realtime: PlanningRealtime(
                uri: Uri.parse('ws://test.invalid/ws/planning'),
                headers: bridge.headers,
                connector: (uri, headers) async => FakeConnection(),
              ),
            ),
          ),
        );
        await tester.pumpAndSettle();
        expect(find.byType(LoginPage), findsOneWidget);
        await tester.enterText(field('Email'), 'x@exemple.ma');
        await tester.enterText(field('Mot de passe'), 'Conduite#2026');
        await submit(tester);
        expect(find.byType(LoginPage), findsNothing);

        final navigation = tester.widget<NavigationBar>(
          find.byType(NavigationBar),
        );
        expect(
          navigation.destinations.map((widget) => widget.key).toList(),
          sections.map((name) => ValueKey('workspace-$name')).toList(),
        );

        if (name == 'STUDENT') {
          await tester.tap(find.byKey(const ValueKey('workspace-messages')));
          await tester.pumpAndSettle();
          expect(find.byType(TabBar), findsOneWidget);
          expect(find.text('Tableau de bord'), findsNothing);
        }
        if (name == 'ADMIN') {
          await tester.tap(find.byKey(const ValueKey('workspace-manage')));
          await tester.pumpAndSettle();
          expect(find.text('Journal d’audit'), findsOneWidget);
          expect(find.text('Personnel'), findsNothing);
        }

        final account = find.byKey(const Key('workspace-account'));
        await tester.tap(
          account.evaluate().isNotEmpty
              ? account
              : find.byKey(const ValueKey('workspace-profile')),
        );
        await tester.pumpAndSettle();
        await tester.tap(find.byKey(const Key('workspace-sign-out')));
        await tester.pumpAndSettle();
        await tester.tap(find.widgetWithText(FilledButton, 'Se déconnecter'));
        await tester.pumpAndSettle();
        expect(find.byType(LoginPage), findsOneWidget);
        expect(await store.read(), isNull);
        await tester.pumpWidget(const SizedBox.shrink());
        await tester.pumpAndSettle();
      },
    );
  }
}
