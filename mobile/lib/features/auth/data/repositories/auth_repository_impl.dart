import 'dart:async';

import '../../domain/entities/contacts.dart';
import '../../domain/entities/license_categories.dart';
import '../../domain/entities/login_outcome.dart';
import '../../domain/entities/my_profile.dart';
import '../../domain/entities/session.dart';
import '../../domain/repositories/auth_repository.dart';
import '../datasources/auth_remote_data_source.dart';
import '../datasources/session_store.dart';

class AuthRepositoryImpl implements AuthRepository {
  AuthRepositoryImpl({required this._remote, required this._store});

  final AuthRemoteDataSource _remote;
  final SessionStore _store;
  final StreamController<Session?> _changes = StreamController<Session?>.broadcast();

  @override
  Stream<Session?> get sessionChanges => _changes.stream;

  /// À brancher sur `AuthorizedTransport.onSessionChanged` (renouvellement, session perdue).
  void notifySessionChanged(Session? session) => _changes.add(session);

  Future<Session> _open(Session session) async {
    await _store.write(session);
    _changes.add(session);
    return session;
  }

  @override
  Future<Session?> currentSession() => _store.read();

  @override
  Future<LoginOutcome> login({required String identifier, required String password}) async {
    final outcome = await _remote.login(identifier, password);
    if (outcome is SignedIn) await _open(outcome.session);
    return outcome;
  }

  @override
  Future<LoginOutcome> loginWithGoogle({required String idToken}) async {
    final outcome = await _remote.loginWithGoogle(idToken);
    if (outcome is SignedIn) await _open(outcome.session);
    return outcome;
  }

  @override
  Future<Session> verifySecondFactor({required String challengeToken, required String code}) async =>
      _open(await _remote.verifySecondFactor(challengeToken, code));

  @override
  Future<TotpEnrollment> startTotpEnrollment({required String challengeToken}) =>
      _remote.startEnrollment(challengeToken);

  @override
  Future<EnrollmentCompleted> confirmTotpEnrollment({required String challengeToken, required String code}) =>
      _remote.confirmEnrollment(challengeToken, code);

  @override
  Future<Session> openEnrolledSession(Session session) => _open(session);

  /// La session locale est fermée même si le serveur est injoignable.
  @override
  Future<void> logout() async {
    final session = await _store.read();
    await _store.clear();
    _changes.add(null);
    if (session == null) return;
    try {
      await _remote.logout(session.refreshToken);
    } on Exception {
      // déjà déconnecté localement ; le refresh token expirera côté serveur
    }
  }

  @override
  Future<void> register({
    required String identifier,
    required String password,
    required String firstName,
    required String lastName,
    required String licenseCategory,
  }) =>
      _remote.register({
        'identifier': identifier,
        'password': password,
        'firstName': firstName,
        'lastName': lastName,
        'licenseCategory': licenseCategory,
      });

  @override
  Future<Session> activate({required String identifier, required String code, required String password}) async =>
      _open(await _remote.activate(identifier, code, password));

  @override
  Future<void> resendActivationCode({required String identifier}) => _remote.resendActivationCode(identifier);

  @override
  Future<void> requestPasswordReset({required String identifier}) => _remote.requestPasswordReset(identifier);

  @override
  Future<void> confirmPasswordReset({required String identifier, required String code, required String newPassword}) =>
      _remote.confirmPasswordReset(identifier, code, newPassword);

  @override
  Future<void> changePassword({required String currentPassword, required String newPassword}) =>
      _remote.changePassword(currentPassword, newPassword);

  @override
  Future<MyProfile> myProfile() => _remote.myProfile();

  @override
  Future<List<LicenseCategory>> offeredCategories() => _remote.offeredCategories();

  @override
  Future<MyProfile> updateMyProfile({
    required int expectedVersion,
    required String firstName,
    required String lastName,
    required String email,
    required String phone,
    String? licenseCategory,
    String? currentPassword,
    String? googleIdToken,
  }) =>
      _remote.updateMyProfile({
        'expectedVersion': expectedVersion,
        'firstName': firstName,
        'lastName': lastName,
        'email': email,
        'phone': phone,
        'licenseCategory': ?licenseCategory,
        'currentPassword': ?currentPassword,
        'googleIdToken': ?googleIdToken,
      });

  @override
  Future<void> sendContactCode(ContactKind kind) => _remote.sendContactCode(kind);

  @override
  Future<void> confirmContact(ContactKind kind, String code) => _remote.confirmContact(kind, code);

  @override
  Future<void> cancelContact(ContactKind kind) => _remote.cancelContact(kind);

  @override
  Future<TotpStatus> totpStatus() => _remote.totpStatus();

  @override
  Future<List<String>> regenerateRecoveryCodes({required String code}) => _remote.regenerateRecoveryCodes(code);
}
