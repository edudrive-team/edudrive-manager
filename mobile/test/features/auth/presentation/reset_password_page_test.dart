import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/reset_password_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

void main() {
  Future<AuthFixture> open(WidgetTester tester) async {
    final f = AuthFixture();
    await f.open(tester, ResetPasswordPage(resetPassword: ResetPassword(f.repository), identifier: 'salma@exemple.ma'));
    return f;
  }

  testWidgets('mot de passe faible, code refusé, puis changement réussi', (tester) async {
    final f = await open(tester);
    await tester.enterText(field('Code à 6 chiffres'), '000000');
    await tester.enterText(field('Nouveau mot de passe'), 'faible');
    await submit(tester);
    expect(find.textContaining('Mot de passe trop faible'), findsOneWidget);
    expect(f.server.requests, isEmpty);

    f.replies['password-reset/confirm'] =
        (body) => body['code'] == '123456' ? jsonResponse(204, null) : apiError(400, 'INVALID_CODE');
    await tester.enterText(field('Nouveau mot de passe'), 'Nouveau#2026');
    await submit(tester);
    expect(find.textContaining('code expiré'), findsOneWidget);

    await tester.enterText(field('Code à 6 chiffres'), '123456');
    await submit(tester);
    expect(f.lastBody, {'identifier': 'salma@exemple.ma', 'code': '123456', 'newPassword': 'Nouveau#2026'});
    expect(f.result, isTrue);
    expect(await f.store.read(), isNull, reason: 'il faut se reconnecter');
  });

  testWidgets('renvoi du code après une minute', (tester) async {
    final f = await open(tester);
    final resend = find.byKey(const Key('auth-resend'));
    expect(tester.widget<TextButton>(resend).onPressed, isNull);
    await tester.pump(const Duration(seconds: 61));
    await tester.tap(resend);
    await tester.pumpAndSettle();
    expect(f.paths, ['password-reset/request']);
  });
}
