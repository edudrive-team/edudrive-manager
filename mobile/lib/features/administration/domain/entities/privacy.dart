/// Demande d'effacement des données personnelles (§3.5.9) : l'élève demande, l'admin décide.
enum ErasureStatus {
  requested,
  completed,
  rejected,
  cancelled;

  static ErasureStatus fromApi(String v) => ErasureStatus.values.byName(v.toLowerCase());

  String get apiName => name.toUpperCase();
}

class ErasureRequest {
  const ErasureRequest({
    required this.id,
    required this.userId,
    required this.status,
    required this.reason,
    required this.requestedAt,
    required this.decidedAt,
    required this.decisionReason,
    required this.version,
  });

  final String id;
  final String userId;
  final ErasureStatus status;
  final String? reason;
  final DateTime requestedAt;
  final DateTime? decidedAt;

  /// Motif du refus, montré à l'élève.
  final String? decisionReason;
  final int version;

  bool get isOpen => status == ErasureStatus.requested;
}

/// Demande avec le nom de l'élève, pour la liste de l'admin.
class ErasureRequestItem {
  const ErasureRequestItem({required this.request, required this.firstName, required this.lastName, required this.contact});

  final ErasureRequest request;
  final String firstName;
  final String lastName;
  final String? contact;
}

/// Détail pour l'admin : empêchements par domaine (ex. leçon à venir). Vide : validable.
class ErasureReview {
  const ErasureReview({required this.item, required this.blockers});

  final ErasureRequestItem item;
  final Map<String, List<String>> blockers;

  bool get canApprove => item.request.isOpen && blockers.isEmpty;
}
