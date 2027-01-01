import '../../domain/repositories/biometrics.dart';
import 'secure_session_store.dart';

/// Choix gardé dans le même coffre chiffré que la session.
class SecureBiometricPreferences implements BiometricPreferences {
  SecureBiometricPreferences([SecureKeyValueStore? storage]) : _storage = storage ?? FlutterSecureKeyValueStore();

  static const enabledKey = 'edudrive.biometric.enabled.v1';
  static const offeredKey = 'edudrive.biometric.offered.v1';

  final SecureKeyValueStore _storage;

  @override
  Future<String?> enabledFor() => _storage.read(enabledKey);

  @override
  Future<void> enable(String userId) => _storage.write(enabledKey, userId);

  @override
  Future<void> disable() => _storage.delete(enabledKey);

  @override
  Future<String?> offeredTo() => _storage.read(offeredKey);

  @override
  Future<void> markOffered(String userId) => _storage.write(offeredKey, userId);
}

/// Pour les tests et le développement, comme `InMemorySessionStore`.
class InMemoryBiometricPreferences implements BiometricPreferences {
  String? enabled, offered;

  @override
  Future<String?> enabledFor() async => enabled;

  @override
  Future<void> enable(String userId) async => enabled = userId;

  @override
  Future<void> disable() async => enabled = null;

  @override
  Future<String?> offeredTo() async => offered;

  @override
  Future<void> markOffered(String userId) async => offered = userId;
}
