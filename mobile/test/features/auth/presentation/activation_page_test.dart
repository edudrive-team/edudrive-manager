import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/activation_page.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

void main() {
  final resend = find.byKey(const Key('auth-resend'));
  ActivationPage page(AuthFixture f, {bool codeSent = false}) => ActivationPage(
        activateAccount: ActivateAccount(f.repository),
        identifier: 'salma@exemple.ma',
        password: 'Conduite#2026',
        codeSent: codeSent,
      );

  testWidgets('mauvais code puis bon code : session ouverte, écran fermé', (tester) async {
    final f = AuthFixture();
    f.replies['activate'] = (body) => body['code'] == '123456'
        ? jsonResponse(200, sessionJson('a1', 'r1'))
        : apiError(400, 'INVALID_CODE', 'refus serveur');
    await f.open(tester, page(f));

    await tester.enterText(field('Code à 6 chiffres'), '000000');
    await submit(tester);
    expect(find.textContaining('code expiré'), findsOneWidget);
    expect(await f.store.read(), isNull);

    await tester.enterText(field('Code à 6 chiffres'), '123456');
    await submit(tester);
    expect(f.lastBody, {'identifier': 'salma@exemple.ma', 'code': '123456', 'password': 'Conduite#2026'});
    expect((await f.store.read())!.accessToken, 'a1');
    expect(find.byType(ActivationPage), findsNothing);
  });

  testWidgets('code incomplet : rien n’est envoyé', (tester) async {
    final f = AuthFixture();
    await f.open(tester, page(f));
    await tester.enterText(field('Code à 6 chiffres'), '12a3');
    await submit(tester);
    expect(find.text('Le code comporte 6 chiffres.'), findsOneWidget);
    expect(f.server.requests, isEmpty);
  });

  testWidgets('renvoi du code : une minute d’attente entre deux demandes', (tester) async {
    final f = AuthFixture();
    await f.open(tester, page(f, codeSent: true));
    expect(tester.widget<TextButton>(resend).onPressed, isNull);

    await tester.pump(const Duration(seconds: 61));
    await tester.tap(resend);
    await tester.pumpAndSettle();
    expect(f.paths, ['activation-code']);
    expect(f.lastBody, {'identifier': 'salma@exemple.ma'});
    expect(tester.widget<TextButton>(resend).onPressed, isNull);
  });

  testWidgets('renvoi refusé (réseau) : message, et nouvel essai possible tout de suite', (tester) async {
    final f = AuthFixture();
    f.replies['activation-code'] = (_) => throw const DomainFailure.network('coupé');
    await f.open(tester, page(f));
    await tester.tap(resend);
    await tester.pumpAndSettle();
    expect(find.text('Connexion impossible. Vérifiez le réseau.'), findsOneWidget);
    expect(tester.widget<TextButton>(resend).onPressed, isNotNull);
  });
}
