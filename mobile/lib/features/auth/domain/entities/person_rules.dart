import 'failure.dart';

/// Règles de saisie des personnes, les mêmes que `PersonName` et `ContactIdentifier` côté serveur.
/// Un retour immédiat pour l'utilisateur ; le serveur reste l'arbitre.

/// Lettres de toute écriture (accents, arabe), puis espace, tiret ou apostrophe entre deux lettres.
final _name = RegExp(r"^\p{L}[\p{L}\p{M}]*(?:[ '-]\p{L}[\p{L}\p{M}]*)*$", unicode: true);

final _email = RegExp(r'^[A-Za-z0-9_%+-]+(?:\.[A-Za-z0-9_%+-]+)*'
    r'@(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\.)+[A-Za-z]{2,63}$');

final _phone = RegExp(r'^(?:0|\+212|00212)([5-7]\d{8})$');

const maxNameLength = 50;
const maxEmailLength = 254;

/// Nom sans espaces en trop, ou null s'il est refusé (2 à 50 lettres).
String? normalizePersonName(String raw) {
  final name = raw.replaceAll('’', "'").replaceAll(RegExp(r'\s+'), ' ').trim();
  final length = name.runes.length;
  return length >= 2 && length <= maxNameLength && _name.hasMatch(name) ? name : null;
}

/// Email en minuscules, ou null. Tout domaine valide est accepté.
String? normalizeEmail(String raw) {
  final email = raw.trim();
  final valid = email.length <= maxEmailLength && email.indexOf('@') <= 64 && _email.hasMatch(email);
  return valid ? email.toLowerCase() : null;
}

/// Numéro marocain sous la forme `+212XXXXXXXXX`, ou null.
String? normalizeMoroccanPhone(String raw) {
  final match = _phone.firstMatch(raw.replaceAll(RegExp(r'[\s.()-]'), ''));
  return match == null ? null : '+212${match[1]}';
}

/// Nom normalisé, ou refus INVALID_NAME sur le champ [field] de l'API.
String requirePersonName(String raw, String field) =>
    normalizePersonName(raw) ?? (throw _refusal('INVALID_NAME', 'Nom ou prénom invalide.', field));

/// Email et téléphone au bon format s'ils sont remplis, l'un des deux au moins.
///
/// Une valeur laissée telle quelle ([savedEmail], [savedPhone]) est gardée, même enregistrée avant
/// ces règles : le serveur fait de même.
void requireContact(String? email, String? phone, {String? savedEmail, String? savedPhone}) {
  final hasEmail = (email ?? '').trim().isNotEmpty, hasPhone = (phone ?? '').trim().isNotEmpty;
  if (!hasEmail && !hasPhone) {
    throw const DomainFailure(code: 'CONTACT_REQUIRED', message: 'Email ou téléphone obligatoire.');
  }
  if (hasEmail && email != savedEmail && normalizeEmail(email!) == null) {
    throw _refusal('INVALID_EMAIL', 'Adresse email invalide.', 'email');
  }
  if (hasPhone && phone != savedPhone && normalizeMoroccanPhone(phone!) == null) {
    throw _refusal('INVALID_PHONE', 'Numéro de téléphone invalide.', 'phone');
  }
}

DomainFailure _refusal(String code, String message, String field) =>
    DomainFailure(code: code, message: message, fields: {field: message});
