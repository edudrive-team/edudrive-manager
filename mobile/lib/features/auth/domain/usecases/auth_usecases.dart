import 'dart:convert';

import '../entities/contacts.dart';
import '../entities/license_categories.dart';
import '../entities/failure.dart';
import '../entities/login_outcome.dart';
import '../entities/my_profile.dart';
import '../entities/session.dart';
import '../entities/person_rules.dart';
import '../repositories/auth_repository.dart';
import '../repositories/google_identity.dart';

/// Cas d'usage des écrans ouverts sans session : connexion, inscription, activation, mot de passe.
class AuthUseCases {
  AuthUseCases(AuthRepository repository, {GoogleIdentity google = const NoGoogleIdentity()})
      : login = Login(repository),
        googleLogin = GoogleLogin(repository, google),
        verifySecondFactor = VerifySecondFactor(repository),
        enrollTotp = EnrollTotp(repository),
        registerStudent = RegisterStudent(repository),
        activateAccount = ActivateAccount(repository),
        resetPassword = ResetPassword(repository),
        offeredCategories = GetOfferedCategories(repository);

  final Login login;
  final GoogleLogin googleLogin;
  final VerifySecondFactor verifySecondFactor;
  final EnrollTotp enrollTotp;
  final RegisterStudent registerStudent;
  final ActivateAccount activateAccount;
  final ResetPassword resetPassword;
  final GetOfferedCategories offeredCategories;
}

/// Catégories de permis proposées par l'école (inscription, profil, personnel).
class GetOfferedCategories {
  const GetOfferedCategories(this._repository);
  final AuthRepository _repository;

  Future<List<LicenseCategory>> call() => _repository.offeredCategories();
}

/// Connexion par email ou téléphone. Un admin reçoit [SecondFactorRequired].
class Login {
  const Login(this._repository);
  final AuthRepository _repository;

  Future<LoginOutcome> call({required String identifier, required String password}) {
    final id = identifier.trim();
    if (id.isEmpty || password.isEmpty) {
      throw const DomainFailure(code: 'MISSING_CREDENTIALS', message: 'Identifiant et mot de passe obligatoires.');
    }
    return _repository.login(identifier: id, password: password);
  }
}

/// Connexion ou première inscription avec Google (§3.1.1). Un admin reçoit [SecondFactorRequired].
class GoogleLogin {
  const GoogleLogin(this._repository, this._google);
  final AuthRepository _repository;
  final GoogleIdentity _google;

  /// Faux : le bouton n'est pas proposé.
  bool get isAvailable => _google.isAvailable;

  /// null si l'utilisateur ferme la fenêtre de Google.
  Future<LoginOutcome?> call() async {
    final token = await _google.idToken();
    return token == null ? null : _repository.loginWithGoogle(idToken: token);
  }
}

/// Second facteur de l'administrateur.
class VerifySecondFactor {
  const VerifySecondFactor(this._repository);
  final AuthRepository _repository;

  Future<Session> call({required MfaChallenge challenge, required String code}) {
    if (challenge.step != SecondFactorStep.totp) {
      throw const DomainFailure(code: 'ENROLLMENT_REQUIRED', message: 'Activez d\'abord la double authentification.');
    }
    return _repository.verifySecondFactor(challengeToken: challenge.token, code: code.replaceAll(RegExp(r'\s'), ''));
  }
}

/// Activation du TOTP à la première connexion d'un administrateur.
class EnrollTotp {
  const EnrollTotp(this._repository);
  final AuthRepository _repository;

  Future<TotpEnrollment> start(MfaChallenge challenge) =>
      _repository.startTotpEnrollment(challengeToken: challenge.token);

  /// Le serveur active le TOTP ; la session reste fermée tant que [finish] n'est pas appelé.
  Future<EnrollmentCompleted> confirm({required MfaChallenge challenge, required String code}) {
    final digits = code.replaceAll(RegExp(r'\s'), '');
    if (!RegExp(r'^\d{6}$').hasMatch(digits)) {
      throw const DomainFailure(code: 'INVALID_TOTP_FORMAT', message: 'Le code comporte 6 chiffres.');
    }
    return _repository.confirmTotpEnrollment(challengeToken: challenge.token, code: digits);
  }

  /// Après affichage des codes de secours : ouvre la session de l'administrateur.
  Future<Session> finish(EnrollmentCompleted completed) => _repository.openEnrolledSession(completed.session);
}

class Logout {
  const Logout(this._repository);
  final AuthRepository _repository;

  Future<void> call() => _repository.logout();
}

/// Session enregistrée au démarrage de l'application.
class RestoreSession {
  const RestoreSession(this._repository);
  final AuthRepository _repository;

  Future<Session?> call() => _repository.currentSession();
}

/// Inscription en ligne d'un élève, puis activation avec le code reçu.
class RegisterStudent {
  const RegisterStudent(this._repository);
  final AuthRepository _repository;

  Future<void> call({
    required String identifier,
    required String password,
    required String firstName,
    required String lastName,
    required String licenseCategory,
  }) {
    final first = requirePersonName(firstName, 'firstName'), last = requirePersonName(lastName, 'lastName');
    if (normalizeEmail(identifier) == null && normalizeMoroccanPhone(identifier) == null) {
      throw const DomainFailure(code: 'INVALID_IDENTIFIER', message: 'Email ou numéro de téléphone invalide.');
    }
    final problems = passwordProblems(password);
    if (problems.isNotEmpty) {
      throw DomainFailure(code: 'WEAK_PASSWORD', message: 'Mot de passe : ${problems.join(', ')}.');
    }
    return _repository.register(
      identifier: identifier.trim(),
      password: password,
      firstName: first,
      lastName: last,
      licenseCategory: licenseCategory,
    );
  }
}

class ActivateAccount {
  const ActivateAccount(this._repository);
  final AuthRepository _repository;

  Future<Session> call({required String identifier, required String code, required String password}) =>
      _repository.activate(identifier: identifier.trim(), code: code.trim(), password: password);

  Future<void> resendCode(String identifier) => _repository.resendActivationCode(identifier: identifier.trim());
}

class ResetPassword {
  const ResetPassword(this._repository);
  final AuthRepository _repository;

  Future<void> request(String identifier) => _repository.requestPasswordReset(identifier: identifier.trim());

  Future<void> confirm({required String identifier, required String code, required String newPassword}) {
    final problems = passwordProblems(newPassword);
    if (problems.isNotEmpty) {
      throw DomainFailure(code: 'WEAK_PASSWORD', message: 'Mot de passe : ${problems.join(', ')}.');
    }
    return _repository.confirmPasswordReset(identifier: identifier.trim(), code: code.trim(), newPassword: newPassword);
  }
}

/// Le serveur ferme toutes les sessions, celle-ci comprise : la session locale est fermée aussi, et
/// l'application revient à la connexion.
class ChangePassword {
  const ChangePassword(this._repository);
  final AuthRepository _repository;

  Future<void> call({required String currentPassword, required String newPassword}) async {
    final problems = passwordProblems(newPassword);
    if (problems.isNotEmpty) {
      throw DomainFailure(code: 'WEAK_PASSWORD', message: 'Mot de passe : ${problems.join(', ')}.');
    }
    await _repository.changePassword(currentPassword: currentPassword, newPassword: newPassword);
    await _repository.logout();
  }
}

class GetMyProfile {
  const GetMyProfile(this._repository);
  final AuthRepository _repository;

  Future<MyProfile> call() => _repository.myProfile();
}

class UpdateMyProfile {
  const UpdateMyProfile(this._repository, [this._google = const NoGoogleIdentity()]);
  final AuthRepository _repository;
  final GoogleIdentity _google;

  /// Vrai si l'email ou le téléphone change ou disparaît : le serveur redemande alors l'identité.
  /// Un contact déjà en attente n'est pas une nouvelle demande.
  static bool changesContact(MyProfile current, {required String email, required String phone}) =>
      _changed(email, current.email, current.pending.email, normalizeEmail) ||
      _changed(phone, current.phone, current.pending.phone, normalizeMoroccanPhone);

  static bool _changed(String typed, String? saved, String? pending, String? Function(String) normalize) {
    final raw = typed.trim(), value = normalize(raw) ?? raw;
    if (raw == (saved ?? '') || value == saved) return false;
    return value.isEmpty || value != pending;
  }

  /// [currentPassword] : seulement si [changesContact]. Un compte sans mot de passe se reconnecte avec
  /// Google, une fois la saisie contrôlée.
  Future<MyProfile> call(
    MyProfile current, {
    required String firstName,
    required String lastName,
    required String email,
    required String phone,
    String? licenseCategory,
    String? currentPassword,
  }) async {
    requireContact(email.trim(), phone.trim(), savedEmail: current.email, savedPhone: current.phone);
    final first = requirePersonName(firstName, 'firstName'), last = requirePersonName(lastName, 'lastName');
    final sensitive = changesContact(current, email: email, phone: phone);
    return _repository.updateMyProfile(
      expectedVersion: current.version,
      firstName: first,
      lastName: last,
      email: email.trim(),
      phone: phone.trim(),
      licenseCategory: licenseCategory == current.student?.licenseCategory ? null : licenseCategory,
      currentPassword: sensitive && current.hasPassword ? currentPassword : null,
      googleIdToken: sensitive && !current.hasPassword ? await _googleProof() : null,
    );
  }

  Future<String> _googleProof() async {
    if (!_google.isAvailable) {
      throw const DomainFailure(code: 'GOOGLE_REAUTH_UNAVAILABLE', message: 'Google indisponible sur cet appareil.');
    }
    return await _google.idToken() ??
        (throw const DomainFailure(code: 'GOOGLE_CANCELLED', message: 'Connexion avec Google annulée.'));
  }
}

/// Confirmation de mon nouvel email ou téléphone.
class VerifyMyContact implements ContactVerification {
  const VerifyMyContact(this._repository);
  final AuthRepository _repository;

  @override
  Future<void> sendCode(ContactKind kind) => _repository.sendContactCode(kind);

  @override
  Future<void> confirm(ContactKind kind, String code) => _repository.confirmContact(kind, code);

  @override
  Future<void> cancel(ContactKind kind) => _repository.cancelContact(kind);
}

/// Règles du mot de passe (cahier §3.1.1), les mêmes que `PasswordPolicy` côté serveur.
enum PasswordRule {
  length('8 caractères minimum'),
  uppercase('une majuscule'),
  digit('un chiffre'),
  special('un caractère spécial'),

  /// Limite de BCrypt, refusée par le serveur.
  maxBytes('72 octets maximum');

  const PasswordRule(this.label);
  final String label;
}

/// Règles non respectées : un retour immédiat, le serveur reste l'arbitre.
Set<PasswordRule> brokenPasswordRules(String password) => {
      if (password.runes.length < 8) PasswordRule.length,
      if (!password.runes.any((r) => String.fromCharCode(r) != String.fromCharCode(r).toLowerCase()))
        PasswordRule.uppercase,
      if (!RegExp(r'\d').hasMatch(password)) PasswordRule.digit,
      if (!RegExp(r'[^\p{L}\p{N}\s]', unicode: true).hasMatch(password)) PasswordRule.special,
      if (utf8.encode(password).length > 72) PasswordRule.maxBytes,
    };

List<String> passwordProblems(String password) => [for (final rule in brokenPasswordRules(password)) rule.label];
