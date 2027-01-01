import 'package:local_auth/local_auth.dart';
import 'package:local_auth_android/local_auth_android.dart';

import '../../domain/repositories/biometrics.dart';

/// Adaptateur de `local_auth` (BiometricPrompt sur Android, Face ID ou Touch ID sur iOS).
class LocalBiometricAuthenticator implements BiometricAuthenticator {
  LocalBiometricAuthenticator([LocalAuthentication? plugin]) : _plugin = plugin ?? LocalAuthentication();
  final LocalAuthentication _plugin;

  @override
  Future<bool> isAvailable() async {
    try {
      return await _plugin.canCheckBiometrics && (await _plugin.getAvailableBiometrics()).isNotEmpty;
    } on Exception {
      return false;
    }
  }

  @override
  Future<bool> authenticate(BiometricPrompt prompt) async {
    try {
      return await _plugin.authenticate(
        localizedReason: prompt.reason,
        authMessages: [AndroidAuthMessages(signInTitle: prompt.title, cancelButton: prompt.cancel)],
        // Empreinte ou visage seulement : le code du téléphone ne suffit pas.
        biometricOnly: true,
      );
    } on Exception {
      // Annulation, trop d'essais, capteur occupé... : la connexion classique prend le relais.
      return false;
    }
  }
}
