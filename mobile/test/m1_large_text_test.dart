import 'dart:io';

import 'package:edudrive_mobile/core/theme/app_theme.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/contacts.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'features/administration/presentation/contact_verification_test.dart' show withStudent;
import 'support/auth_app.dart';
import 'support/m1_fakes.dart';
import 'support/m1_pages.dart';

/// Écrans de M1 sur un petit téléphone, texte à 200 % (cahier §3.5.9) : rien ne déborde, rien n'est
/// coupé.
const phone = Size(360, 740);

void main() {
  /// La police de test dessine des carrés, deux fois plus larges que du texte réel : les vraies
  /// largeurs demandent Roboto, fournie avec Flutter.
  setUpAll(() async {
    final fonts = '${Platform.environment['FLUTTER_ROOT']}/bin/cache/artifacts/material_fonts';
    final roboto = FontLoader('Roboto');
    for (final weight in ['Regular', 'Medium', 'Bold']) {
      roboto.addFont(File('$fonts/Roboto-$weight.ttf').readAsBytes().then((b) => ByteData.view(b.buffer)));
    }
    await roboto.load();
  });

  void large(WidgetTester tester) {
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
  }

  void onPhone(WidgetTester tester) {
    tester.view
      ..physicalSize = phone
      ..devicePixelRatio = 1;
    addTearDown(tester.view.reset);
  }

  /// Aucun texte coupé, du haut en bas de la page. Un débordement, lui, fait échouer le test seul.
  Future<void> expectNothingCut(WidgetTester tester) async {
    final cut = <String>{};
    final scrollables = find.byWidgetPredicate((w) => w is Scrollable && w.axisDirection == AxisDirection.down);
    void look() {
      for (final e in find.byType(RichText).evaluate()) {
        final paragraph = e.renderObject! as RenderParagraph;
        if (paragraph.didExceedMaxLines) cut.add(paragraph.text.toPlainText());
      }
    }

    look();
    if (scrollables.evaluate().isNotEmpty) {
      final position = tester.state<ScrollableState>(scrollables.first).position;
      for (var i = 0; i < 40 && position.pixels < position.maxScrollExtent; i++) {
        position.jumpTo((position.pixels + 400).clamp(0, position.maxScrollExtent));
        await tester.pumpAndSettle();
        look();
      }
    }
    expect(cut, isEmpty);
  }

  for (final MapEntry(key: name, value: page) in authPages.entries) {
    for (final language in ['fr', 'en', 'ar']) {
      testWidgets('$name ($language)', (tester) async {
        large(tester);
        final f = AuthFixture();
        await f.open(tester, page(f), locale: Locale(language), size: phone, theme: eduDriveTheme());
        await expectNothingCut(tester);
      });
    }
  }

  for (final MapEntry(key: path, value: role) in m1Pages.entries) {
    for (final language in ['fr', 'ar']) {
      testWidgets('$path ($language)', (tester) async {
        large(tester);
        onPhone(tester);
        await tester.pumpWidget(filledFixture(role).app(path, locale: Locale(language), theme: eduDriveTheme()));
        await tester.pumpAndSettle();
        await expectNothingCut(tester);
      });
    }
  }

  for (final language in ['fr', 'en', 'ar']) {
    testWidgets('profil : identité redemandée ($language)', (tester) async {
      onPhone(tester);
      large(tester);
      for (final hasPassword in [true, false]) {
        final f = M1Fixture()..auth.set(hasPassword: hasPassword);
        await tester.pumpWidget(KeyedSubtree(key: UniqueKey(), child: f.app('/profile', locale: Locale(language))));
        await tester.pumpAndSettle();
        final email = find.widgetWithText(TextFormField, 'salma@exemple.ma');
        await tester.ensureVisible(email);
        await tester.enterText(email, 'autre@exemple.ma');
        await tester.pumpAndSettle();
        expect(find.byKey(const Key('identity-check')), findsOneWidget);
        await expectNothingCut(tester);
      }
    });

    testWidgets('invitation, contacts en attente et saisie du code ($language)', (tester) async {
      onPhone(tester);
      large(tester);
      Future<void> open(AccountStatus status) async {
        final f = withStudent(UserRole.admin,
            status: status,
            invitedAt: DateTime(2027, 1, 2, 9, 30),
            pending: const PendingContacts(email: 'salma.berrada.nouvelle@exemple.ma', phone: '+212600000000'));
        await tester.pumpWidget(KeyedSubtree(
          key: UniqueKey(),
          child: f.app('/admin/students/s-1', locale: Locale(language)),
        ));
        await tester.pumpAndSettle();
      }

      await open(AccountStatus.pending);
      await expectNothingCut(tester);
      await open(AccountStatus.active);
      await tester.ensureVisible(find.byKey(const Key('confirm-email')));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('confirm-email')));
      await tester.pumpAndSettle();
      expect(find.byType(AlertDialog), findsOneWidget);
      await expectNothingCut(tester);
    });
  }
}
