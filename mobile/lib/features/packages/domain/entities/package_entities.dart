/// Forfaits d'heures de conduite (cahier §3.3.2). Les minutes sont des entiers.
library;

enum PackageStatus {
  active,
  exhausted,
  expired,
  cancelled;

  static PackageStatus fromApi(String v) => PackageStatus.values.byName(v.toLowerCase());
}

/// Alertes calculées par le serveur à la lecture (§3.1.5).
enum PackageAlert {
  lowBalance,
  expiringSoon,
  exhausted,
  expired;

  static PackageAlert fromApi(String v) => switch (v) {
        'LOW_BALANCE' => PackageAlert.lowBalance,
        'EXPIRING_SOON' => PackageAlert.expiringSoon,
        'EXHAUSTED' => PackageAlert.exhausted,
        'EXPIRED' => PackageAlert.expired,
        _ => throw ArgumentError('Alerte inconnue : $v'),
      };

  String get apiName => switch (this) {
        PackageAlert.lowBalance => 'LOW_BALANCE',
        PackageAlert.expiringSoon => 'EXPIRING_SOON',
        PackageAlert.exhausted => 'EXHAUSTED',
        PackageAlert.expired => 'EXPIRED',
      };
}

/// Offre du catalogue ; copiée dans le forfait au moment de l'attribution.
class PackageOffer {
  const PackageOffer({
    required this.id,
    required this.name,
    required this.licenseCategory,
    required this.drivingMinutes,
    required this.mockExams,
    required this.validityDays,
    required this.active,
  });

  final String id;
  final String name;
  final String licenseCategory;
  final int drivingMinutes;
  final int mockExams;
  final int validityDays;
  final bool active;
}

/// Données saisies pour créer ou modifier une offre.
class OfferDraft {
  const OfferDraft({
    required this.name,
    required this.licenseCategory,
    required this.drivingMinutes,
    required this.mockExams,
    required this.validityDays,
    this.active = true,
  });

  final String name;
  final String licenseCategory;
  final int drivingMinutes;
  final int mockExams;
  final int validityDays;
  final bool active;
}

class StudentPackage {
  const StudentPackage({
    required this.id,
    required this.studentId,
    required this.offerId,
    required this.offerName,
    required this.licenseCategory,
    required this.status,
    required this.startsOn,
    required this.expiresOn,
    required this.totalMinutes,
    required this.heldMinutes,
    required this.consumedMinutes,
    required this.availableMinutes,
    required this.totalMockExams,
    required this.usedMockExams,
    required this.alerts,
    required this.version,
  });

  final String id;
  final String studentId;
  final String offerId;
  final String offerName;
  final String licenseCategory;
  final PackageStatus status;
  final DateTime startsOn;
  final DateTime expiresOn;
  final int totalMinutes;

  /// Minutes retenues pour des leçons confirmées, pas encore passées.
  final int heldMinutes;
  final int consumedMinutes;

  /// Utilisable pour réserver (jamais négatif dans la réponse).
  final int availableMinutes;
  final int totalMockExams;
  final int usedMockExams;
  final Set<PackageAlert> alerts;
  final int version;

  int get remainingMockExams => totalMockExams - usedMockExams;

  /// Part consommée, de 0 à 1 (pour une jauge).
  double get usedRatio => totalMinutes <= 0 ? 1 : ((heldMinutes + consumedMinutes) / totalMinutes).clamp(0, 1);
}

enum LedgerEntryType {
  credit,
  hold,
  release,
  settle,
  adjust,
  mockExam;

  static LedgerEntryType fromApi(String v) => switch (v) {
        'MOCK_EXAM' => LedgerEntryType.mockExam,
        _ => LedgerEntryType.values.byName(v.toLowerCase()),
      };
}

/// Mouvement du registre ; la somme des mouvements d'un forfait est son solde disponible.
class LedgerEntry {
  const LedgerEntry({
    required this.id,
    required this.type,
    required this.minutesDelta,
    required this.lessonId,
    required this.reason,
    required this.authorId,
    required this.createdAt,
  });

  final String id;
  final LedgerEntryType type;
  final int minutesDelta;
  final String? lessonId;
  final String? reason;
  final String? authorId;
  final DateTime createdAt;
}

/// Ligne de la vue d'ensemble du secrétariat.
class PackageOverviewItem {
  const PackageOverviewItem({
    required this.studentId,
    required this.firstName,
    required this.lastName,
    required this.package,
  });

  final String studentId;
  final String firstName;
  final String lastName;
  final StudentPackage package;
}
