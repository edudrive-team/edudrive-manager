import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:edudrive_mobile/core/config/session_bridge.dart';
import 'package:edudrive_mobile/core/config/school_time.dart';
import 'package:edudrive_mobile/core/config/resource_directory.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/core/routing/planning_routes.dart';
import 'package:edudrive_mobile/features/booking/presentation/state/async_controller.dart';

import 'support/planning_fixtures.dart';

void main() {
  test(
    'Une réponse ancienne ne remplace pas une recherche plus récente',
    () async {
      final controller = AsyncController<int>(),
          first = Completer<int>(),
          second = Completer<int>();
      final a = controller.load(() => first.future),
          b = controller.load(() => second.future);
      second.complete(2);
      await b;
      first.complete(1);
      await a;
      expect(controller.data, 2);
      controller.dispose();
    },
  );
  test('Une réponse après destruction ne notifie plus les widgets', () async {
    final controller = AsyncController<int>(), pending = Completer<int>();
    final task = controller.load(() => pending.future);
    controller.dispose();
    pending.complete(1);
    await task;
    expect(controller.data, isNull);
  });
  test('Un échec est visible, puis une actualisation peut réussir', () async {
    final controller = AsyncController<int>();
    await controller.load(
      () => Future.error(const ApiFailure(503, 'PROVIDER_UNAVAILABLE')),
    );
    expect(controller.error, isA<ApiFailure>());
    expect(controller.loading, isFalse);
    await controller.load(() async => 4);
    expect(controller.data, 4);
    expect(controller.error, isNull);
    controller.dispose();
  });
  test('M1 est absent par défaut, aucun en-tête inventé', () async {
    final bridge = SessionBridge();
    expect(bridge.session, isNull);
    expect(await bridge.headers(), isEmpty);
    bridge.dispose();
  });
  test('Déconnexion M1 : identité et en-têtes sont effacés', () async {
    final bridge = SessionBridge();
    bridge.connect(
      MemberSession(
        actorId: studentId,
        displayName: 'Salma',
        permissions: studentPermissions,
        studentId: studentId,
      ),
      () async => {'Authorization': 'Bearer réel fourni par M1'},
    );
    expect(await bridge.headers(), contains('Authorization'));
    bridge.disconnect();
    expect(await bridge.headers(), isEmpty);
    expect(bridge.session, isNull);
    bridge.dispose();
  });
  test(
    'L’annuaire absent n’accorde jamais de ressource fictive',
    () => expect(
      const UnconnectedDirectory().vehicles(),
      throwsA(isA<DirectoryUnavailable>()),
    ),
  );
  test('Chaque clé de traduction existe en français, arabe et anglais', () {
    final keys = AppStrings.values['fr']!.keys.toSet();
    for (final locale in ['ar', 'en']) {
      expect(AppStrings.values[locale]!.keys.toSet(), keys);
      expect(
        AppStrings.values[locale]!.values.every((v) => v.isNotEmpty),
        isTrue,
      );
    }
  });
  test(
    'Les arguments localisés ne laissent pas de marqueur',
    () => expect(
      const AppStrings('ar').text('minutes', {'value': '60'}),
      '60 دقيقة',
    ),
  );
  test('L’élève ne peut pas ouvrir les outils secrétaire', () {
    final s = MemberSession(
      actorId: studentId,
      displayName: 'Salma',
      permissions: studentPermissions,
      studentId: studentId,
    );
    expect(planningRouteAllowed(s, '/booking/new'), isTrue);
    expect(planningRouteAllowed(s, '/booking/types'), isFalse);
    expect(planningRouteAllowed(s, '/planning/periods'), isFalse);
  });
  test('Les permissions ne sont jamais déduites du nom affiché', () {
    final s = MemberSession(
      actorId: studentId,
      displayName: 'Administrateur',
      permissions: {},
    );
    expect(planningRouteAllowed(s, '/booking/types'), isFalse);
    expect(planningRouteAllowed(null, '/planning/calendar'), isFalse);
  });
  test('Le moniteur accède aux congés et pas aux réservations élève', () {
    final s = MemberSession(
      actorId: instructorId,
      displayName: 'Nadia',
      permissions: instructorPermissions,
      instructorId: instructorId,
    );
    expect(planningRouteAllowed(s, '/planning/periods'), isTrue);
    expect(planningRouteAllowed(s, '/booking/new'), isFalse);
  });
  test('Le secrétaire accède au catalogue selon la permission M1', () {
    final s = MemberSession(
      actorId: 'staff',
      displayName: 'Secrétariat',
      permissions: staffPermissions,
    );
    expect(planningRouteAllowed(s, '/booking/types'), isTrue);
  });
  for (final status in [400, 401, 403, 404, 409, 422, 503]) {
    test('Erreur HTTP $status : message compréhensible sans détail SQL', () {
      final failure = ApiFailure(status, 'PERSISTENCE_CONFLICT');
      expect(AppStrings.values['fr'], contains(failure.messageKey));
      expect(
        const AppStrings('fr').text(failure.messageKey).toLowerCase(),
        isNot(contains('sql')),
      );
    });
  }
  test(
    'Conflit de version : nouvelle confirmation nécessaire',
    () => expect(
      const ApiFailure(409, 'STALE_VERSION').messageKey,
      'staleVersion',
    ),
  );
  test(
    'Un timeout est explicitement un résultat incertain',
    () => expect(const ApiFailure(0, 'NETWORK_TIMEOUT').uncertain, isTrue),
  );
  test('Casablanca suit le Ramadan sans offset +01 fixe', () {
    final time = SchoolTime();
    expect(
      time.local(DateTime.utc(2025, 2, 15, 12)).timeZoneOffset,
      const Duration(hours: 1),
    );
    expect(
      time.local(DateTime.utc(2025, 3, 15, 12)).timeZoneOffset,
      Duration.zero,
    );
  });
  test('La saisie en heure école produit un instant UTC correct', () {
    final time = SchoolTime();
    expect(
      time.atTime(DateTime(2025, 3, 15), 10, 30),
      DateTime.utc(2025, 3, 15, 10, 30),
    );
  });
  test(
    'Le calendrier conserve sept dates civiles au retour à GMT pendant Ramadan',
    () {
      final time = SchoolTime(), start = timeForCivil(2025, 2, 17);
      final end = time.addDays(start, 7);
      expect(time.local(end).day, 24);
      expect(end.difference(start), const Duration(hours: 169));
    },
  );
  test('Le jour de reprise GMT+1 ne devient pas une période de deux jours', () {
    final time = SchoolTime(), start = timeForCivil(2025, 4, 6);
    final end = time.addDays(start, 1);
    expect(time.local(end).day, 7);
    expect(end.difference(start), const Duration(hours: 23));
  });
}

DateTime timeForCivil(int year, int month, int day) =>
    SchoolTime().dayStart(DateTime(year, month, day));
