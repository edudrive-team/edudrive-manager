/// Refus ou panne renvoyé par l'API, sans dépendre du réseau ni de JSON.
///
/// [code] reprend le code métier de l'API (ex. `INVALID_CREDENTIALS`, `STALE_VERSION`) :
/// la présentation choisit son message à partir de lui. Partagé par auth, packages et
/// administration (à déplacer dans `core/errors` quand l'équipe l'aura structuré).
class DomainFailure implements Exception {
  const DomainFailure({
    required this.code,
    required this.message,
    this.statusCode,
    this.fields = const {},
  });

  /// Le serveur n'a pas pu être joint (réseau coupé, délai dépassé).
  const DomainFailure.network(String message)
      : this(code: 'NETWORK_ERROR', message: message);

  final String code;
  final String message;
  final int? statusCode;

  /// Erreurs de validation champ par champ (`fields` de l'API).
  final Map<String, String> fields;

  bool get isUnauthenticated => statusCode == 401;
  bool get isForbidden => statusCode == 403;
  bool get isConflict => statusCode == 409;
  bool get isNetwork => code == 'NETWORK_ERROR';

  @override
  String toString() => 'DomainFailure($statusCode $code: $message)';
}
