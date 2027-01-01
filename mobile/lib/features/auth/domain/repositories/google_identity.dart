/// Compte Google choisi sur l'appareil. L'application n'en garde rien : elle transmet le jeton
/// d'identité au serveur, qui le vérifie et décide.
abstract interface class GoogleIdentity {
  /// Faux si l'application n'a pas de client ID Google ou si la plateforme n'est pas configurée :
  /// le bouton n'est alors pas affiché.
  bool get isAvailable;

  /// Jeton d'identité, ou null si l'utilisateur annule. Les pannes sont des `DomainFailure`.
  Future<String?> idToken();
}

/// Connexion Google non configurée.
class NoGoogleIdentity implements GoogleIdentity {
  const NoGoogleIdentity();

  @override
  bool get isAvailable => false;

  @override
  Future<String?> idToken() async => null;
}
