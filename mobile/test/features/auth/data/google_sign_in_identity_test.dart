import 'package:edudrive_mobile/features/auth/data/datasources/google_sign_in_identity.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:google_sign_in/google_sign_in.dart';

class _Account extends Fake implements GoogleSignInAccount {
  _Account(this._token);
  final String? _token;

  @override
  GoogleSignInAuthentication get authentication => GoogleSignInAuthentication(idToken: _token);
}

class _Plugin extends Fake implements GoogleSignIn {
  final List<String?> initializedWith = [];
  Object? initializeError;
  Object? authenticateError;
  String? token = 'jeton';

  @override
  Future<void> initialize({String? clientId, String? serverClientId, String? nonce, String? hostedDomain}) async {
    initializedWith.add(serverClientId);
    if (initializeError != null) throw initializeError!;
  }

  @override
  Future<GoogleSignInAccount> authenticate({List<String> scopeHint = const []}) async =>
      authenticateError == null ? _Account(token) : throw authenticateError!;
}

void main() {
  late _Plugin plugin;
  late GoogleSignInIdentity google;
  final failed = throwsA(isA<DomainFailure>().having((e) => e.code, 'code', 'GOOGLE_SIGN_IN_FAILED'));

  setUp(() {
    plugin = _Plugin();
    google = GoogleSignInIdentity(serverClientId: 'web-id', plugin: plugin);
  });

  test('jeton obtenu avec le client ID Web, une seule initialisation', () async {
    expect(await google.idToken(), 'jeton');
    expect(await google.idToken(), 'jeton');
    expect(plugin.initializedWith, ['web-id']);
  });

  test('annulation : null, sans erreur', () async {
    plugin.authenticateError = const GoogleSignInException(code: GoogleSignInExceptionCode.canceled);
    expect(await google.idToken(), isNull);
  });

  test('panne de Google, jeton absent ou erreur du plugin : échec traduisible', () async {
    plugin.authenticateError =
        const GoogleSignInException(code: GoogleSignInExceptionCode.clientConfigurationError);
    await expectLater(google.idToken(), failed);
    plugin.authenticateError = Exception('canal');
    await expectLater(google.idToken(), failed);
    plugin
      ..authenticateError = null
      ..token = null;
    await expectLater(google.idToken(), failed);
  });

  test('initialisation ratée : réessayée au prochain appui', () async {
    plugin.initializeError = Exception('services Google absents');
    await expectLater(google.idToken(), failed);
    plugin.initializeError = null;
    expect(await google.idToken(), 'jeton');
  });

  test('disponible seulement sur Android avec un client ID', () {
    addTearDown(() => debugDefaultTargetPlatformOverride = null);
    debugDefaultTargetPlatformOverride = TargetPlatform.android;
    expect(google.isAvailable, isTrue);
    expect(GoogleSignInIdentity(serverClientId: '', plugin: plugin).isAvailable, isFalse);
    debugDefaultTargetPlatformOverride = TargetPlatform.iOS;
    expect(google.isAvailable, isFalse);
  });
}
