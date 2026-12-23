/// Lecture prudente des champs JSON de l'API (dates ISO, nombres, chaînes facultatives).
/// Partagé par les modèles d'auth, packages et administration.
library;

String str(Map<String, dynamic> json, String key) => json[key] as String;

String? optStr(Map<String, dynamic> json, String key) => json[key] as String?;

int integer(Map<String, dynamic> json, String key) => (json[key] as num).toInt();

bool boolean(Map<String, dynamic> json, String key) => json[key] as bool;

/// Instant ISO-8601 (`2026-12-18T09:30:00Z`), converti en heure locale par l'appelant si besoin.
DateTime instant(Map<String, dynamic> json, String key) => DateTime.parse(json[key] as String);

DateTime? optInstant(Map<String, dynamic> json, String key) {
  final v = json[key];
  return v == null ? null : DateTime.parse(v as String);
}

/// Date sans heure (`2026-12-18`).
DateTime date(Map<String, dynamic> json, String key) => DateTime.parse(json[key] as String);

DateTime? optDate(Map<String, dynamic> json, String key) {
  final v = json[key];
  return v == null ? null : DateTime.parse(v as String);
}

/// Date au format attendu par l'API (`yyyy-MM-dd`).
String apiDate(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

List<String> strings(Map<String, dynamic> json, String key) =>
    ((json[key] as List?) ?? const []).map((e) => e as String).toList();

List<Map<String, dynamic>> objects(Map<String, dynamic> json, String key) =>
    ((json[key] as List?) ?? const []).cast<Map<String, dynamic>>();
