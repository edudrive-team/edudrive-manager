import '../entities/contacts.dart';
import '../entities/license_categories.dart';
import '../entities/login_outcome.dart';
import '../entities/my_profile.dart';
import '../entities/session.dart';

/// Authentification et compte de l'utilisateur connecté (M1).
abstract interface class AuthRepository {
  /// Session enregistrée sur l'appareil, ou null.
  Future<Session?> currentSession();

  /// Émet la nouvelle session après connexion ou renouvellement, et null après déconnexion
  /// ou session expirée (refresh refusé) : la présentation revient alors à l'écran de connexion.
  Stream<Session?> get sessionChanges;

  /// Catégories de permis proposées à l'inscription ; public, sans connexion.
  Future<List<LicenseCategory>> offeredCategories();

  Future<LoginOutcome> login({required String identifier, required String password});

  /// Jeton d'identité Google, vérifié par le serveur ; crée un compte élève si l'email est inconnu.
  Future<LoginOutcome> loginWithGoogle({required String idToken});

  /// Administrateur : code TOTP à 6 chiffres ou code de secours (`ABCD-EF23`).
  Future<Session> verifySecondFactor({required String challengeToken, required String code});

  Future<TotpEnrollment> startTotpEnrollment({required String challengeToken});

  /// TOTP activé côté serveur ; la session renvoyée n'est **pas encore ouverte** : l'appelant
  /// montre d'abord les codes de secours, puis appelle [openEnrolledSession].
  Future<EnrollmentCompleted> confirmTotpEnrollment({required String challengeToken, required String code});

  /// Ouvre la session obtenue par [confirmTotpEnrollment] (enregistrée et annoncée).
  Future<Session> openEnrolledSession(Session session);

  Future<void> logout();

  Future<void> register({
    required String identifier,
    required String password,
    required String firstName,
    required String lastName,
    required String licenseCategory,
  });

  Future<Session> activate({required String identifier, required String code, required String password});

  Future<void> resendActivationCode({required String identifier});

  Future<void> requestPasswordReset({required String identifier});

  Future<void> confirmPasswordReset({required String identifier, required String code, required String newPassword});

  Future<void> changePassword({required String currentPassword, required String newPassword});

  Future<MyProfile> myProfile();

  /// [email] ou [phone] vide : retiré ; nouveau : en attente de confirmation. [licenseCategory] null : inchangée
  /// (et toujours pour le personnel). Changer un contact exige [currentPassword] ou [googleIdToken].
  Future<MyProfile> updateMyProfile({
    required int expectedVersion,
    required String firstName,
    required String lastName,
    required String email,
    required String phone,
    String? licenseCategory,
    String? currentPassword,
    String? googleIdToken,
  });

  /// Code envoyé au contact en attente, à saisir avec [confirmContact].
  Future<void> sendContactCode(ContactKind kind);

  Future<void> confirmContact(ContactKind kind, String code);

  Future<void> cancelContact(ContactKind kind);

  Future<TotpStatus> totpStatus();

  /// Nouveaux codes de secours (code TOTP exigé) ; les anciens ne valent plus.
  Future<List<String>> regenerateRecoveryCodes({required String code});
}
