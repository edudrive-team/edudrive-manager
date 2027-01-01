import 'package:flutter/foundation.dart';
import 'package:google_sign_in/google_sign_in.dart' hide GoogleIdentity;

import '../../domain/entities/failure.dart';
import '../../domain/repositories/google_identity.dart';

/// Adaptateur de `google_sign_in` (Credential Manager sur Android).
///
/// [serverClientId] est le client ID de type « Application Web » : c'est le destinataire (`aud`)
/// que le serveur exige. Seul Android est configuré ; iOS demande un autre client ID.
class GoogleSignInIdentity implements GoogleIdentity {
  GoogleSignInIdentity({required this.serverClientId, GoogleSignIn? plugin})
      : _plugin = plugin ?? GoogleSignIn.instance;

  /// `--dart-define=GOOGLE_SERVER_CLIENT_ID=...`
  factory GoogleSignInIdentity.environment() =>
      GoogleSignInIdentity(serverClientId: const String.fromEnvironment('GOOGLE_SERVER_CLIENT_ID'));

  final String serverClientId;
  final GoogleSignIn _plugin;
  Future<void>? _ready;

  @override
  bool get isAvailable =>
      serverClientId.isNotEmpty && !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

  @override
  Future<String?> idToken() async {
    try {
      await _initialize();
      final account = await _plugin.authenticate();
      return account.authentication.idToken ?? (throw _failed('jeton absent'));
    } on GoogleSignInException catch (e) {
      // Android répond aussi « canceled » quand l'empreinte SHA-1 ou le client ID est faux.
      if (e.code == GoogleSignInExceptionCode.canceled) {
        debugPrint('Connexion Google annulée : ${e.description}');
        return null;
      }
      throw _failed('${e.code.name} : ${e.description}');
    } on DomainFailure {
      rethrow;
    } on Exception catch (e) {
      throw _failed('$e');
    }
  }

  /// Une seule initialisation par lancement ; après un échec, le prochain appui réessaie.
  Future<void> _initialize() async {
    try {
      await (_ready ??= _plugin.initialize(serverClientId: serverClientId));
    } catch (_) {
      _ready = null;
      rethrow;
    }
  }

  static DomainFailure _failed(String detail) {
    debugPrint('Connexion Google impossible : $detail');
    return const DomainFailure(code: 'GOOGLE_SIGN_IN_FAILED', message: 'Connexion avec Google impossible.');
  }
}
