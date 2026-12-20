import '../../domain/entities/session.dart';

/// Conservation de la session sur l'appareil.
///
/// Le stockage chiffré réel (Keychain / Keystore) demande un plugin : choix laissé à
/// l'équipe. [InMemorySessionStore] sert aux tests et au développement.
abstract interface class SessionStore {
  Future<Session?> read();

  Future<void> write(Session session);

  Future<void> clear();
}

class InMemorySessionStore implements SessionStore {
  Session? _session;

  @override
  Future<Session?> read() async => _session;

  @override
  Future<void> write(Session session) async => _session = session;

  @override
  Future<void> clear() async => _session = null;
}
