import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/auth_remote_data_source.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/data/repositories/auth_repository_impl.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_transport.dart';

/// Écrans d'authentification sur un faux serveur : vrais cas d'usage, vrai dépôt.
class AuthFixture {
  /// Réponse par fin de chemin (`login`, `password-reset/request`...) ; 202 vide par défaut.
  final Map<String, ApiReply> replies = {};
  final store = InMemorySessionStore();
  late final server = FakeTransport((r) async {
    final reply = replies[r.path.replaceFirst('/api/v1/auth/', '')];
    return reply == null ? jsonResponse(202, {'message': 'ok'}) : reply(r.json! as Map);
  });
  late final repository =
      AuthRepositoryImpl(remote: AuthRemoteDataSource(public: server, authorized: server), store: store);

  List<String> get paths => [for (final r in server.requests) r.path.replaceFirst('/api/v1/auth/', '')];
  Map<Object?, Object?> get lastBody => server.requests.last.json! as Map;

  /// [page] est ouverte depuis un accueil, pour vérifier aussi sa fermeture et son résultat.
  Object? result;
  Future<void> open(WidgetTester tester, Widget page, {Locale locale = const Locale('fr')}) async {
    tester.view.physicalSize = const Size(900, 1800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(MaterialApp(
      locale: locale,
      supportedLocales: AppStrings.supported,
      localizationsDelegates: const [AppStrings.delegate, ...GlobalMaterialLocalizations.delegates],
      home: Builder(
        builder: (context) => TextButton(
          onPressed: () async =>
              result = await Navigator.push<Object?>(context, MaterialPageRoute(builder: (_) => page)),
          child: const Text('accueil'),
        ),
      ),
    ));
    await tester.tap(find.text('accueil'));
    await tester.pumpAndSettle();
  }
}

typedef ApiReply = ApiResponse Function(Map<Object?, Object?> body);

Finder field(String label) => find.widgetWithText(TextFormField, label);

Future<void> submit(WidgetTester tester) async {
  await tester.tap(find.byKey(const Key('auth-submit')));
  await tester.pumpAndSettle();
}
