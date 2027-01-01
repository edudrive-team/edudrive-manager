import 'dart:convert';

import 'package:edudrive_mobile/core/config/m2_dependencies.dart';
import 'package:edudrive_mobile/core/errors/api_failure.dart';
import 'package:edudrive_mobile/core/network/logical_command.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/login_page.dart';
import 'package:edudrive_mobile/features/booking/domain/entities/booking_drafts.dart';
import 'package:edudrive_mobile/features/booking/domain/entities/booking_models.dart';
import 'package:edudrive_mobile/features/planning/data/datasources/planning_socket.dart';
import 'package:edudrive_mobile/features/planning/presentation/widgets/planning_home.dart';
import 'package:edudrive_mobile/main.dart' as app;
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets(
    'Android · quatre profils M1, réservation et isolation M2 réelles',
    (tester) async {
      const password = String.fromEnvironment('EDUDRIVE_TEST_PASSWORD');
      const rawFixture = String.fromEnvironment('EDUDRIVE_ANDROID_FIXTURE');
      const rawCodes = String.fromEnvironment('EDUDRIVE_TEST_TOTP_CODES');
      expect(password, isNotEmpty);
      final fixture = jsonDecode(rawFixture) as Map<String, dynamic>;
      final codes = jsonDecode(rawCodes) as Map<String, dynamic>;
      await app.main();

      Future<void> until(Finder finder) async {
        for (
          var attempt = 0;
          attempt < 80 && finder.evaluate().isEmpty;
          attempt++
        ) {
          await tester.pump(const Duration(milliseconds: 250));
        }
        expect(finder, findsOneWidget);
      }

      Future<M2Dependencies> login(String name, {bool admin = false}) async {
        await until(find.byType(LoginPage));
        Finder field(String label) => find.byWidgetPredicate(
          (w) => w is TextField && w.decoration?.labelText == label,
        );
        await tester.enterText(field('Email'), '$name@edudrive.demo');
        await tester.enterText(field('Mot de passe'), password);
        final button = find.text('Se connecter');
        await tester.ensureVisible(button);
        await tester.tap(button);
        if (admin) {
          final verify = find.text('Vérifier');
          await until(verify);
          final window = DateTime.now().millisecondsSinceEpoch ~/ 30000;
          final code = codes['$window'] as String?;
          expect(code, isNotNull, reason: 'Jeton TOTP de recette périmé');
          await tester.enterText(find.byType(TextField).first, code!);
          await tester.ensureVisible(verify);
          await tester.tap(verify);
        }
        await until(find.byType(PlanningHome));
        return M2Scope.of(tester.element(find.byType(PlanningHome)));
      }

      Future<void> logout() async {
        final account = find.byKey(const Key('workspace-account'));
        await tester.tap(
          account.evaluate().isNotEmpty
              ? account
              : find.byKey(const ValueKey('workspace-profile')),
        );
        await tester.pumpAndSettle();
        final signOut = find.byKey(const Key('workspace-sign-out'));
        await tester.ensureVisible(signOut);
        await tester.tap(signOut);
        await tester.pumpAndSettle();
        await tester.tap(find.widgetWithText(FilledButton, 'Se déconnecter'));
        await until(find.byType(LoginPage));
      }

      await tester.pumpAndSettle();
      if (find.byType(PlanningHome).evaluate().isNotEmpty) await logout();
      final student = await login('salma.eleve');
      final studentId = student.session.studentId!;
      expect(student.session.can('MANAGE_TYPES'), isFalse);
      expect(
        (await student.instructors()).any(
          (item) => item.id == fixture['instructorId'],
        ),
        isTrue,
      );
      expect(
        (await student.vehicles()).any(
          (item) => item.id == fixture['vehicleId'],
        ),
        isTrue,
      );
      final balance = (await student.directory.packageFor(studentId))!
          .availableMinutes;

      for (
        var n = 0;
        n < 40 && student.realtime.state != PlanningConnectionState.connected;
        n++
      ) {
        await tester.pump(const Duration(milliseconds: 250));
      }
      expect(student.realtime.state, PlanningConnectionState.connected);
      final revision = student.realtime.revision;
      final slots = await student.booking.slots(
        SlotQuery(
          date: fixture['date'] as String,
          typeId: fixture['lessonTypeId'] as String,
          studentId: studentId,
          instructorId: fixture['instructorId'] as String,
          vehicleId: fixture['vehicleId'] as String,
        ),
      );
      expect(slots, isNotEmpty);
      final slot = slots.first;
      final lesson = await student.booking.create(
        BookingDraft(
          typeId: slot.typeId,
          studentId: studentId,
          start: slot.start,
          instructorId: slot.instructorId,
          vehicleId: fixture['vehicleId'] as String,
        ),
        newCommandId(),
      );
      expect(lesson.status, LessonStatus.confirmed);
      try {
        expect(
          (await student.directory.packageFor(studentId))!.availableMinutes,
          balance - 60,
        );
        final window = CalendarQuery(
          start: slot.start,
          end: slot.end.add(const Duration(minutes: 1)),
          studentId: studentId,
        );
        expect(
          (await student.booking.lessons(window))
              .any((item) => item.id == lesson.id),
          isTrue,
        );
        expect(
          utf8.decode(await student.planning.exportIcs(window)),
          contains(lesson.id),
        );
        for (var n = 0; n < 40 && student.realtime.revision == revision; n++) {
          await tester.pump(const Duration(milliseconds: 250));
        }
        expect(student.realtime.revision, greaterThan(revision));
      } finally {
        await student.booking.edit(
          LessonEdit(
            lessonId: lesson.id,
            version: lesson.version,
            action: 'cancellations',
          ),
          newCommandId(),
        );
      }
      expect(
        (await student.directory.packageFor(studentId))!.availableMinutes,
        balance,
      );
      await logout();

      final teacher = await login('karim.moniteur');
      expect(teacher.session.instructorId, fixture['instructorId']);
      expect(teacher.session.actorId, isNot(studentId));
      expect(student.realtime.state, PlanningConnectionState.disconnected);
      expect(student.names, isEmpty);
      await expectLater(student.booking.types(), throwsA(anything));
      await expectLater(
        student.directory.packageFor(studentId),
        throwsA(isA<ApiFailure>()),
      );
      await logout();

      final staff = await login('secretariat');
      expect(staff.session.can('MANAGE_TYPES'), isTrue);
      expect(
        (await staff.students()).any((item) => item.id == studentId),
        isTrue,
      );
      await logout();

      final admin = await login('admin', admin: true);
      expect(admin.session.can('MANAGE_TYPES'), isTrue);
      expect(admin.session.actorId, isNot(staff.session.actorId));
      await logout();
    },
  );
}
