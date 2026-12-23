import 'dart:async';
import 'dart:convert';

import 'package:edudrive_mobile/features/auth/data/datasources/secure_session_store.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/session.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';

/// Coffre en mémoire ; [gate] retarde les écritures pour simuler un appareil lent.
class FakeVault implements SecureKeyValueStore {
  final Map<String, String> values = {};
  final List<String> calls = [];
  Completer<void>? gate;
  bool failReads = false;

  @override
  Future<String?> read(String key) async {
    calls.add('read');
    if (failReads) throw Exception('Keystore indisponible');
    return values[key];
  }

  @override
  Future<void> write(String key, String value) async {
    calls.add('write');
    await gate?.future;
    values[key] = value;
  }

  @override
  Future<void> delete(String key) async {
    calls.add('delete');
    values.remove(key);
  }
}

Session session(String access) => Session(
      accessToken: access,
      refreshToken: 'refresh-$access',
      expiresAt: DateTime.utc(2026, 12, 20, 10, 15),
      user: const AuthUser(id: 'u-1', firstName: 'Salma', lastName: 'Berrada', role: UserRole.student),
    );

void main() {
  late FakeVault vault;

  setUp(() => vault = FakeVault());

  test('la session survit à un redémarrage (nouvelle instance, même coffre)', () async {
    await SecureSessionStore(vault).write(session('a1'));

    final restored = await SecureSessionStore(vault).read();

    expect(restored!.accessToken, 'a1');
    expect(restored.refreshToken, 'refresh-a1');
    expect(restored.expiresAt, DateTime.utc(2026, 12, 20, 10, 15));
    expect(restored.user.role, UserRole.student);
  });

  test('contenu chiffré par le coffre : jamais de jeton dans un autre stockage', () async {
    await SecureSessionStore(vault).write(session('a1'));
    expect(vault.values.keys, [SecureSessionStore.storageKey]);
    expect(jsonDecode(vault.values[SecureSessionStore.storageKey]!)['accessToken'], 'a1');
  });

  test('une seule lecture du coffre, même pour des lectures simultanées', () async {
    await SecureSessionStore(vault).write(session('a1'));
    vault.calls.clear();
    final store = SecureSessionStore(vault);

    await Future.wait(List.generate(5, (_) => store.read()));
    await store.read();

    expect(vault.calls, ['read']);
  });

  test('déconnexion : effacée du coffre et plus rien après redémarrage', () async {
    final store = SecureSessionStore(vault);
    await store.write(session('a1'));
    await store.clear();

    expect(await store.read(), isNull);
    expect(vault.values, isEmpty);
    expect(await SecureSessionStore(vault).read(), isNull);
  });

  test('une déconnexion n\'est pas écrasée par une écriture plus lente lancée avant', () async {
    final store = SecureSessionStore(vault);
    vault.gate = Completer<void>();

    final slowWrite = store.write(session('a2'));
    final logout = store.clear();
    vault.gate!.complete();
    await Future.wait([slowWrite, logout]);

    expect(vault.calls, ['write', 'delete']);
    expect(vault.values, isEmpty);
    expect(await store.read(), isNull);
  });

  test('contenu illisible : effacé, pas de session, pas d\'exception', () async {
    vault.values[SecureSessionStore.storageKey] = '{"format":"ancien"';

    expect(await SecureSessionStore(vault).read(), isNull);
    await pumpEventQueue();
    expect(vault.values, isEmpty);
  });

  test('coffre indisponible à la lecture : pas de session, l\'application démarre', () async {
    vault.failReads = true;
    expect(await SecureSessionStore(vault).read(), isNull);
  });

  test('adaptateur flutter_secure_storage : appels transmis au plugin', () async {
    FlutterSecureStorage.setMockInitialValues({});
    final adapter = FlutterSecureKeyValueStore();

    await adapter.write('k', 'v');
    expect(await adapter.read('k'), 'v');
    await adapter.delete('k');
    expect(await adapter.read('k'), isNull);
  });
}
