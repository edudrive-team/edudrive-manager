import 'documents.dart';

/// Heure d'ouverture ou de fermeture (sans date).
class ClockTime implements Comparable<ClockTime> {
  const ClockTime(this.hour, this.minute);

  /// `08:00` ou `08:00:00`.
  factory ClockTime.parse(String text) {
    final parts = text.split(':');
    return ClockTime(int.parse(parts[0]), int.parse(parts[1]));
  }

  final int hour;
  final int minute;

  int get minutes => hour * 60 + minute;

  @override
  int compareTo(ClockTime other) => minutes.compareTo(other.minutes);

  @override
  String toString() => '${hour.toString().padLeft(2, '0')}:${minute.toString().padLeft(2, '0')}';

  @override
  bool operator ==(Object other) => other is ClockTime && other.minutes == minutes;

  @override
  int get hashCode => minutes;
}

/// Plage d'ouverture : ouverture incluse, fermeture exclue.
class TimeRange {
  const TimeRange(this.opens, this.closes);

  final ClockTime opens;
  final ClockTime closes;
}

/// Horaires par jour (1 = lundi ... 7 = dimanche, comme `DateTime.weekday`). Jour absent : fermé.
typedef WeeklyHours = Map<int, List<TimeRange>>;

/// Informations publiques de l'auto-école (`GET /api/v1/school`).
class SchoolInfo {
  const SchoolInfo({required this.name, this.address, this.phone, this.email, required this.openingHours});

  final String name;
  final String? address;
  final String? phone;
  final String? email;
  final WeeklyHours openingHours;

  /// Ouvert à cette heure locale ?
  bool isOpenAt(DateTime local) {
    final t = ClockTime(local.hour, local.minute);
    return (openingHours[local.weekday] ?? const [])
        .any((r) => t.compareTo(r.opens) >= 0 && t.compareTo(r.closes) < 0);
  }
}

class DocumentTypeInfo {
  const DocumentTypeInfo({required this.type, required this.label, required this.canExpire, required this.required});

  final DocumentType type;
  final String label;
  final bool canExpire;
  final bool required;
}

/// Configuration complète (`GET /api/v1/admin/settings`).
class SchoolSettings extends SchoolInfo {
  const SchoolSettings({
    required super.name,
    super.address,
    super.phone,
    super.email,
    required super.openingHours,
    required this.documentTypes,
    required this.lowBalanceMinutes,
    required this.expiringWithinDays,
    required this.updatedAt,
    required this.version,
  });

  final List<DocumentTypeInfo> documentTypes;

  /// Seuils des alertes de forfait.
  final int lowBalanceMinutes;
  final int expiringWithinDays;
  final DateTime? updatedAt;
  final int version;

  Set<DocumentType> get requiredDocuments => {for (final d in documentTypes) if (d.required) d.type};
}

/// Modification de la configuration (administrateur).
class SettingsChanges {
  const SettingsChanges({
    required this.name,
    this.address,
    this.phone,
    this.email,
    required this.openingHours,
    required this.requiredDocuments,
    required this.lowBalanceMinutes,
    required this.expiringWithinDays,
  });

  final String name;
  final String? address;
  final String? phone;
  final String? email;
  final WeeklyHours openingHours;
  final Set<DocumentType> requiredDocuments;
  final int lowBalanceMinutes;
  final int expiringWithinDays;
}
