import 'dart:convert';
import 'dart:io';

import 'package:edudrive_mobile/main.dart' as app;

import 'dart:typed_data';

import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';
import 'package:edudrive_mobile/core/api_client.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/native_calendar_files.dart';

import 'package:edudrive_mobile/core/config/m2_dependencies.dart';
import 'package:edudrive_mobile/core/network/logical_command.dart';
import 'package:edudrive_mobile/features/booking/domain/entities/booking_drafts.dart';
import 'package:edudrive_mobile/features/planning/domain/entities/planning_drafts.dart';
import 'package:edudrive_mobile/features/planning/presentation/widgets/planning_home.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_socket.dart';
import '../test/support/planning_fixtures.dart';
import '../test/features/booking/booking_widgets_test.dart'
    show openRoute, selectResource, tapVisible, disposeApp;

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();
  testWidgets(
    'Android · parcours élève simulé en trois écrans et moins d’une minute',
    (tester) async {
      final fixture = PlanningFixture();
      await tester.pumpWidget(fixture.app());
      await tester.pumpAndSettle();
      final watch = Stopwatch()..start();
      await openRoute(tester, '/booking/new');
      await selectResource(tester, 'Type de leçon', 'Conduite en ville');
      await selectResource(tester, 'Moniteur', 'Nadia');
      await selectResource(tester, 'Véhicule', 'Clio');
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Rechercher'));
      await tapVisible(tester, find.widgetWithText(FilledButton, 'Choisir'));
      await tapVisible(
        tester,
        find.widgetWithText(FilledButton, 'Confirmer la réservation'),
      );
      watch.stop();
      expect(fixture.api.createCount, 1);
      expect(
        watch.elapsed,
        lessThan(const Duration(minutes: 1)),
        reason: 'Parcours automatisé avec API simulée',
      );
      // La mesure réelle est également inscrite dans la sortie de l’essai.
      debugPrint('EDUDRIVE_BOOKING_SIMULATED_MS=${watch.elapsedMilliseconds}');
      await disposeApp(tester, fixture);
    },
  );
  testWidgets('Android · calendrier et attente avec réponses simulées', (
    tester,
  ) async {
    final fixture = PlanningFixture();
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/calendar');
    expect(find.text('Conduite en ville'), findsOneWidget);
    Navigator.of(tester.element(find.text('Conduite en ville'))).pop();
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/waitlist');
    expect(find.text('Active'), findsOneWidget);
    await disposeApp(tester, fixture);
  });
  testWidgets('Android · espace moniteur et congés simulés', (tester) async {
    final fixture = PlanningFixture(role: 'instructor');
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/periods');
    expect(find.text('Disponible'), findsOneWidget);
    expect(fixture.api.requests.last.query['instructorId'], instructorId);
    await disposeApp(tester, fixture);
  });
  testWidgets('Android · espace secrétaire et sessions simulées', (
    tester,
  ) async {
    final fixture = PlanningFixture(role: 'staff');
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    await openRoute(tester, '/planning/exams');
    expect(find.text('Planifier une session'), findsOneWidget);
    await tapVisible(tester, find.text('Inscriptions'));
    expect(find.text('Places disponibles : 4'), findsOneWidget);
    await disposeApp(tester, fixture);
  });
  testWidgets('Android · arabe RTL et refus d’une route privée', (
    tester,
  ) async {
    final fixture = PlanningFixture(locale: const Locale('ar'));
    await tester.pumpWidget(fixture.app());
    await tester.pumpAndSettle();
    expect(
      Directionality.of(tester.element(find.text('حجز درس'))),
      TextDirection.rtl,
    );
    await openRoute(tester, '/booking/types');
    expect(find.text('ليست لديك الصلاحية المطلوبة.'), findsOneWidget);
    await disposeApp(tester, fixture);
  });
  testWidgets(
    'Android · plugin natif de fichier ICS sans permission de stockage',
    (tester) async {
      final files = NativeCalendarFiles();
      final handle = await files.save(
        Uint8List.fromList(
          utf8.encode('BEGIN:VCALENDAR\r\nVERSION:2.0\r\nEND:VCALENDAR\r\n'),
        ),
      );
      expect(await File(handle).exists(), isTrue);
      expect(await File(handle).readAsString(), contains('BEGIN:VCALENDAR'));
      await File(handle).delete();
    },
  );
  testWidgets(
    'Android · Spring Boot réel refuse les opérations sans session M1',
    (tester) async {
      const base = String.fromEnvironment(
        'EDUDRIVE_BACKEND_TEST_URL',
        defaultValue: 'http://10.0.2.2:18080',
      );
      final api = EduDriveApi(baseUrl: base);
      try {
        final description = await api.get('/v3/api-docs');
        expect(
          (description as Map)['paths'],
          contains('/api/v1/planning/calendar.ics'),
        );
        await expectLater(
          api.get('/api/v1/planning/waitlist'),
          throwsA(
            isA<ApiFailure>()
                .having((e) => e.status, 'status', 401)
                .having((e) => e.code, 'code', 'AUTHENTICATION_REQUIRED'),
          ),
        );
      } finally {
        api.close();
      }
    },
  );
  testWidgets('Android · connexion M1, planning privé et déconnexion', (
    tester,
  ) async {
    const email = String.fromEnvironment('EDUDRIVE_TEST_ACCOUNT');
    const password = String.fromEnvironment('EDUDRIVE_TEST_PASSWORD');
    // Le jeu de données est fourni uniquement par le lanceur de recette isolée.
    expect(email, isNotEmpty);
    expect(password, isNotEmpty);
    app.main();
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField).first, email);
    await tester.enterText(find.byType(TextField).last, password);
    await tester.tap(find.text('Se connecter'));
    final logout = find.byTooltip('Déconnexion');
    for (
      var attempt = 0;
      attempt < 60 && logout.evaluate().isEmpty;
      attempt++
    ) {
      await tester.pump(const Duration(milliseconds: 250));
    }
    expect(logout, findsOneWidget);
    final dependencies=M2Scope.of(tester.element(find.byType(PlanningHome)));
      final student = dependencies.session.studentId!;
      final pack = await dependencies.directory.packageFor(student);
      expect(pack, isNotNull);
      final start = DateTime.now().toUtc().add(const Duration(days:3));
      final window = CalendarQuery(studentId:student,start:start,end:start.add(const Duration(days:1)));
      await dependencies.booking.lessons(window);
      final ics=await dependencies.planning.exportIcs(window);
      expect(utf8.decode(ics), contains('BEGIN:VCALENDAR'));
      final type=(await dependencies.booking.types()).firstWhere((t)=>t.name=='Recette Android');
      for(var n=0;n<40 && dependencies.realtime.state!=PlanningConnectionState.connected;n++){
        await tester.pump(const Duration(milliseconds:250));
      }
      expect(dependencies.realtime.state,PlanningConnectionState.connected);
      final revision=dependencies.realtime.revision;
      final entry=await dependencies.planning.join(WaitDraft(studentId:student,typeId:type.id,from:start,to:window.end),newCommandId());
      try{
        expect((await dependencies.planning.waitlist(student)).any((w)=>w.id==entry.id),isTrue);
        for(var n=0;n<40 && dependencies.realtime.revision==revision;n++){
          await tester.pump(const Duration(milliseconds:250));
        }
        expect(dependencies.realtime.revision,greaterThan(revision));
      }finally{await dependencies.planning.cancelWait(entry.id,newCommandId());}
      await tester.tap(logout);
    for (
      var attempt = 0;
      attempt < 60 && find.text('Se connecter').evaluate().isEmpty;
      attempt++
    ) {
      await tester.pump(const Duration(milliseconds: 250));
    }
    expect(find.text('Se connecter'), findsOneWidget);
    expect(logout, findsNothing);
  });
}
