import 'dart:async';
import 'dart:convert';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../../domain/entities/session.dart';
import '../models/auth_models.dart';
import 'session_store.dart';

/// Coffre clé-valeur chiffré de l'appareil (Keystore Android, Keychain iOS).
///
/// Port minimal pour tester [SecureSessionStore] sans plugin natif.
abstract interface class SecureKeyValueStore {
  Future<String?> read(String key);

  Future<void> write(String key, String value);

  Future<void> delete(String key);
}

/// Adaptateur de `flutter_secure_storage` :
/// - Android : chiffrement AES-GCM, clé protégée par l'Android Keystore ; données effacées si la
///   clé n'est plus lisible (réinstallation, restauration de sauvegarde) ;
/// - iOS : Keychain accessible après le premier déverrouillage, jamais synchronisé vers un autre
///   appareil.
class FlutterSecureKeyValueStore implements SecureKeyValueStore {
  FlutterSecureKeyValueStore([FlutterSecureStorage? storage])
      : _storage = storage ??
            const FlutterSecureStorage(
              aOptions: AndroidOptions(resetOnError: true),
              iOptions: IOSOptions(accessibility: KeychainAccessibility.first_unlock_this_device),
            );

  final FlutterSecureStorage _storage;

  @override
  Future<String?> read(String key) => _storage.read(key: key);

  @override
  Future<void> write(String key, String value) => _storage.write(key: key, value: value);

  @override
  Future<void> delete(String key) => _storage.delete(key: key);
}

/// Session conservée chiffrée sur l'appareil : l'utilisateur reste connecté après un redémarrage.
///
/// - Une seule lecture du coffre, puis cache mémoire ([AuthorizedTransport] lit la session à
///   chaque requête).
/// - Écritures et effacements exécutés dans l'ordre d'appel : une déconnexion ne peut pas être
///   écrasée par un renouvellement plus lent.
/// - Contenu illisible (format ancien, coffre réinitialisé) : effacé, l'utilisateur se reconnecte.
class SecureSessionStore implements SessionStore {
  SecureSessionStore([SecureKeyValueStore? storage]) : _storage = storage ?? FlutterSecureKeyValueStore();

  /// Le suffixe de version permet de changer de format sans relire un ancien contenu.
  static const storageKey = 'edudrive.session.v1';

  final SecureKeyValueStore _storage;
  Future<Session?>? _loaded;
  Future<void> _pending = Future<void>.value();

  @override
  Future<Session?> read() => _loaded ??= _load();

  @override
  Future<void> write(Session session) {
    _loaded = Future.value(session);
    return _enqueue(() => _storage.write(storageKey, jsonEncode(SessionModel.toStorage(session))));
  }

  @override
  Future<void> clear() {
    _loaded = Future.value(null);
    return _enqueue(() => _storage.delete(storageKey));
  }

  Future<Session?> _load() async {
    await _pending;
    final String? raw;
    try {
      raw = await _storage.read(storageKey);
    } on Exception {
      return null; // coffre indisponible : pas de session, sans bloquer l'application
    }
    if (raw == null) return null;
    try {
      return SessionModel.fromStorage(jsonDecode(raw) as Map<String, dynamic>);
    } on Object {
      unawaited(_enqueue(() => _storage.delete(storageKey)));
      return null;
    }
  }

  Future<void> _enqueue(Future<void> Function() action) {
    final next = _pending.then((_) => action());
    _pending = next.catchError((Object _) {}); // un échec ne bloque pas les opérations suivantes
    return next;
  }
}
