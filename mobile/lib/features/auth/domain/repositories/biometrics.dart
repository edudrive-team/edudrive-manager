/// Textes de la fenêtre système, dans la langue de l'application.
typedef BiometricPrompt = ({String title, String reason, String cancel});

/// Empreinte ou visage vérifié par le système du téléphone. L'application ne reçoit qu'un oui ou
/// un non : aucune donnée biométrique ne lui parvient, ni ne part vers le serveur.
abstract interface class BiometricAuthenticator {
  /// Vrai si l'appareil a un capteur et au moins une empreinte ou un visage enregistré.
  Future<bool> isAvailable();

  /// Faux si l'utilisateur annule, échoue ou si le système refuse.
  Future<bool> authenticate(BiometricPrompt prompt);
}

/// Choix de l'utilisateur, conservé sur cet appareil seulement.
abstract interface class BiometricPreferences {
  /// Compte qui a activé le déverrouillage, ou null.
  Future<String?> enabledFor();

  Future<void> enable(String userId);

  Future<void> disable();

  /// Dernier compte à qui l'activation a été proposée : on ne la repropose pas.
  Future<String?> offeredTo();

  Future<void> markOffered(String userId);
}

/// Appareil sans biométrie.
class NoBiometrics implements BiometricAuthenticator {
  const NoBiometrics();

  @override
  Future<bool> isAvailable() async => false;

  @override
  Future<bool> authenticate(BiometricPrompt prompt) async => false;
}
