import 'package:edudrive_mobile/features/auth/domain/usecases/auth_usecases.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/forgot_password_page.dart';
import 'package:edudrive_mobile/features/auth/presentation/pages/reset_password_page.dart';
import 'package:flutter_test/flutter_test.dart';

import '../../../support/auth_app.dart';
import '../../../support/fake_transport.dart';

void main() {
  testWidgets('demande du code, nouveau mot de passe, puis retour avec succès', (tester) async {
    final f = AuthFixture();
    await f.open(tester, ForgotPasswordPage(resetPassword: ResetPassword(f.repository)));
    await submit(tester);
    expect(find.text('Champ obligatoire.'), findsOneWidget);
    expect(f.server.requests, isEmpty);

    await tester.enterText(field('Email ou téléphone'), ' salma@exemple.ma ');
    await submit(tester);
    expect(f.paths, ['password-reset/request']);
    expect(find.byType(ResetPasswordPage), findsOneWidget);
    expect(find.text('salma@exemple.ma'), findsOneWidget);

    await tester.enterText(field('Code à 6 chiffres'), '123456');
    await tester.enterText(field('Nouveau mot de passe'), 'Nouveau#2026');
    await submit(tester);
    expect(find.text('accueil'), findsOneWidget);
    expect(f.result, isTrue);
  });

  testWidgets('envoi des codes indisponible : on reste sur l’écran', (tester) async {
    final f = AuthFixture();
    f.replies['password-reset/request'] = (_) => apiError(503, 'CODE_DELIVERY_UNAVAILABLE');
    await f.open(tester, ForgotPasswordPage(resetPassword: ResetPassword(f.repository), identifier: 'a@b.ma'));
    await submit(tester);
    expect(find.text('L’envoi des codes est indisponible pour le moment.'), findsOneWidget);
    expect(find.byType(ForgotPasswordPage), findsOneWidget);
  });
}
