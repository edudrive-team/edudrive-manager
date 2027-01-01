import '../../domain/entities/contacts.dart';
import '../../domain/entities/license_categories.dart';
import '../../domain/entities/login_outcome.dart';
import '../../domain/entities/my_profile.dart';
import '../../domain/entities/session.dart';
import '../models/auth_models.dart';
import '../models/json_read.dart';
import 'api_transport.dart';

/// Appels HTTP de l'authentification. [_public] sans jeton, [_authorized] avec jeton et
/// renouvellement automatique.
class AuthRemoteDataSource {
  AuthRemoteDataSource({required this._public, required this._authorized, DateTime Function()? clock})
      : _clock = clock ?? DateTime.now;

  final ApiTransport _public;
  final ApiTransport _authorized;
  final DateTime Function() _clock;

  static const _auth = '/api/v1/auth';

  Future<LoginOutcome> login(String identifier, String password) async {
    final json = await _public.callObject(
        ApiRequest('POST', '$_auth/login', json: {'identifier': identifier, 'password': password}));
    return LoginOutcomeModel.fromJson(json, receivedAt: _clock());
  }

  Future<LoginOutcome> loginWithGoogle(String idToken) async => LoginOutcomeModel.fromJson(
      await _public.callObject(ApiRequest('POST', '$_auth/oauth/google', json: {'idToken': idToken})),
      receivedAt: _clock());

  Future<Session> verifySecondFactor(String challengeToken, String code) async => SessionModel.fromJson(
      await _public.callObject(
          ApiRequest('POST', '$_auth/login/totp', json: {'challengeToken': challengeToken, 'code': code})),
      receivedAt: _clock());

  Future<TotpEnrollment> startEnrollment(String challengeToken) async => TotpEnrollmentModel.fromJson(
      await _public.callObject(ApiRequest('POST', '$_auth/totp/enrollment', json: {'challengeToken': challengeToken})));

  Future<EnrollmentCompleted> confirmEnrollment(String challengeToken, String code) async {
    final json = await _public.callObject(
        ApiRequest('POST', '$_auth/totp/enrollment/confirm', json: {'challengeToken': challengeToken, 'code': code}));
    return EnrollmentCompleted(
      session: SessionModel.fromJson(json['session'] as Map<String, dynamic>, receivedAt: _clock()),
      recoveryCodes: strings(json, 'recoveryCodes'),
    );
  }

  /// Appelé par [AuthorizedTransport] : jamais en parallèle.
  Future<Session> refresh(String refreshToken) async => SessionModel.fromJson(
      await _public.callObject(ApiRequest('POST', '$_auth/refresh', json: {'refreshToken': refreshToken})),
      receivedAt: _clock());

  Future<void> logout(String refreshToken) =>
      _public.call(ApiRequest('POST', '$_auth/logout', json: {'refreshToken': refreshToken}));

  Future<void> register(Map<String, String> body) => _public.call(ApiRequest('POST', '$_auth/register', json: body));

  Future<Session> activate(String identifier, String code, String password) async => SessionModel.fromJson(
      await _public.callObject(ApiRequest('POST', '$_auth/activate',
          json: {'identifier': identifier, 'code': code, 'password': password})),
      receivedAt: _clock());

  Future<void> resendActivationCode(String identifier) =>
      _public.call(ApiRequest('POST', '$_auth/activation-code', json: {'identifier': identifier}));

  Future<void> requestPasswordReset(String identifier) =>
      _public.call(ApiRequest('POST', '$_auth/password-reset/request', json: {'identifier': identifier}));

  Future<void> confirmPasswordReset(String identifier, String code, String newPassword) => _public.call(ApiRequest(
      'POST', '$_auth/password-reset/confirm',
      json: {'identifier': identifier, 'code': code, 'newPassword': newPassword}));

  Future<void> changePassword(String currentPassword, String newPassword) => _authorized.call(ApiRequest(
      'PUT', '/api/v1/me/password', json: {'currentPassword': currentPassword, 'newPassword': newPassword}));

  Future<List<LicenseCategory>> offeredCategories() async => [
        for (final c in await _public.callList(const ApiRequest.get('/api/v1/school/license-categories')))
          LicenseCategory(code: str(c as Map<String, dynamic>, 'code'), label: str(c, 'label')),
      ];

  Future<MyProfile> myProfile() async =>
      MyProfileModel.fromJson(await _authorized.callObject(const ApiRequest.get('/api/v1/me')));

  Future<MyProfile> updateMyProfile(Map<String, Object> body) async =>
      MyProfileModel.fromJson(await _authorized.callObject(ApiRequest('PUT', '/api/v1/me', json: body)));

  Future<void> sendContactCode(ContactKind kind) =>
      _authorized.call(ApiRequest('POST', '/api/v1/me/contacts/${kind.apiName}/code'));

  Future<void> confirmContact(ContactKind kind, String code) => _authorized
      .call(ApiRequest('POST', '/api/v1/me/contacts/${kind.apiName}/confirm', json: {'code': code}));

  Future<void> cancelContact(ContactKind kind) =>
      _authorized.call(ApiRequest('DELETE', '/api/v1/me/contacts/${kind.apiName}'));

  Future<TotpStatus> totpStatus() async {
    final json = await _authorized.callObject(const ApiRequest.get('/api/v1/me/totp'));
    return TotpStatus(enabled: boolean(json, 'enabled'), remainingRecoveryCodes: integer(json, 'remainingRecoveryCodes'));
  }

  Future<List<String>> regenerateRecoveryCodes(String code) async => strings(
      await _authorized.callObject(ApiRequest('POST', '/api/v1/me/totp/recovery-codes', json: {'code': code})),
      'recoveryCodes');
}
