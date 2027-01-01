import 'package:edudrive_mobile/core/theme/app_theme.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'support/auth_app.dart';
import 'support/m1_pages.dart';

/// Écrans de M1 (cahier §3.5.9) : contrastes des deux thèmes, boutons nommés et assez grands.
///
/// La police de test, en carrés pleins, donne la couleur exacte du texte, sans lissage.
void main() {
  for (final brightness in Brightness.values) {
    group('contrastes et libellés, thème ${brightness.name}', () {
      Future<void> expectAccessible(WidgetTester tester) async {
        final semantics = tester.ensureSemantics();
        await expectLater(tester, meetsGuideline(textContrastGuideline));
        await expectLater(tester, meetsGuideline(labeledTapTargetGuideline));
        await expectLater(tester, meetsGuideline(androidTapTargetGuideline));
        semantics.dispose();
      }

      for (final MapEntry(key: name, value: page) in authPages.entries) {
        testWidgets(name, (tester) async {
          final f = AuthFixture();
          await f.open(tester, page(f), theme: eduDriveTheme(brightness: brightness));
          await expectAccessible(tester);
        });
      }

      for (final MapEntry(key: path, value: role) in m1Pages.entries) {
        testWidgets(path, (tester) async {
          tester.view
            ..physicalSize = const Size(400, 1400)
            ..devicePixelRatio = 1;
          addTearDown(tester.view.reset);
          await tester.pumpWidget(filledFixture(role).app(path, theme: eduDriveTheme(brightness: brightness)));
          await tester.pumpAndSettle();
          await expectAccessible(tester);
        });
      }
    });
  }

  testWidgets('photo de profil annoncée, avec ou sans image', (tester) async {
    final semantics = tester.ensureSemantics();
    final f = filledFixture(UserRole.student);
    await tester.pumpWidget(f.app('/profile'));
    await tester.pumpAndSettle();
    expect(find.bySemanticsLabel('Photo de profil'), findsOneWidget);
    semantics.dispose();
  });
}
