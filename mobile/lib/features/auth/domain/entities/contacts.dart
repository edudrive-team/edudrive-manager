/// Type de contact, avec son nom dans l'API.
enum ContactKind {
  email('EMAIL'),
  phone('PHONE');

  const ContactKind(this.apiName);
  final String apiName;
}

/// Nouveaux contacts pas encore confirmés : l'ancien sert à la connexion et aux envois d'ici là.
class PendingContacts {
  const PendingContacts({this.email, this.phone});

  final String? email;
  final String? phone;

  static const none = PendingContacts();

  Map<ContactKind, String> get values => {ContactKind.email: ?email, ContactKind.phone: ?phone};
}

/// Confirmation d'un contact par le code envoyé dessus, pour soi-même ou au guichet.
abstract interface class ContactVerification {
  /// Nouveau code, un par minute au plus.
  Future<void> sendCode(ContactKind kind);

  Future<void> confirm(ContactKind kind, String code);

  Future<void> cancel(ContactKind kind);
}
