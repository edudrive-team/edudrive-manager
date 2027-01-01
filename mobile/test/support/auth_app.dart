import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/api_transport.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/auth_remote_data_source.dart';
import 'package:edudrive_mobile/features/auth/data/datasources/session_store.dart';
import 'package:edudrive_mobile/features/auth/data/repositories/auth_repository_impl.dart';
import 'package:edudrive_mobile/features/auth/domain/repositories/google_identity.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_transport.dart';

/// Écrans d'authentification sur un faux serveur : vrais cas d'usage, vrai dépôt.
class AuthFixture {
  /// Réponse par fin de chemin (`login`, `password-reset/request`...) ; 202 vide par défaut.
  final Map<String, ApiReply> replies = {};
  /// Liste publique des catégories ; ses appels ne figurent pas dans [requests].
  ApiResponse Function() categories = () => jsonResponse(200, [
        {'code': 'A', 'label': 'Moto'},
        {'code': 'E', 'label': 'Remorque'},
      ]);
  final google = FakeGoogleIdentity();
  final store = InMemorySessionStore();
  late final server = FakeTransport((r) async {
    if (r.path == '/api/v1/school/license-categories') return categories();
    final reply = replies[r.path.replaceFirst('/api/v1/auth/', '')];
    return reply == null ? jsonResponse(202, {'message': 'ok'}) : reply(r.json! as Map);
  });
  late final repository =
      AuthRepositoryImpl(remote: AuthRemoteDataSource(public: server, authorized: server), store: store);

  List<ApiRequest> get requests => [for (final r in server.requests) if (r.path.startsWith('/api/v1/auth/')) r];
  List<String> get paths => [for (final r in requests) r.path.replaceFirst('/api/v1/auth/', '')];
  Map<Object?, Object?> get lastBody => server.requests.last.json! as Map;

  /// [page] est ouverte depuis un accueil, pour vérifier aussi sa fermeture et son résultat.
  Object? result;
  Future<void> open(WidgetTester tester, Widget page,
      {Locale locale = const Locale('fr'), Size size = const Size(900, 1800), ThemeData? theme}) async {
    tester.view.physicalSize = size;
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(MaterialApp(
      theme: theme,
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

/// Fenêtre de Google simulée : [token] null pour une annulation, [failure] pour une panne.
class FakeGoogleIdentity implements GoogleIdentity {
  @override
  bool isAvailable = true;
  String? token = 'jeton-google';
  Object? failure;

  @override
  Future<String?> idToken() async => failure == null ? token : throw failure!;
}

typedef ApiReply = ApiResponse Function(Map<Object?, Object?> body);

Finder field(String label) => find.widgetWithText(TextFormField, label);

/// Choix « Email » ou « Téléphone » du contact.
Future<void> chooseContact(WidgetTester tester, String label) async {
  await tester.tap(find.descendant(of: find.byKey(const Key('identifier-type')), matching: find.text(label)));
  await tester.pumpAndSettle();
}

Future<void> submit(WidgetTester tester) async {
  await tester.tap(find.byKey(const Key('auth-submit')));
  await tester.pumpAndSettle();
}
