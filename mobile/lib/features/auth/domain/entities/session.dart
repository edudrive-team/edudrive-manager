import 'admin_permission.dart';
import 'user_role.dart';

/// Utilisateur connecté, tel que l'API le décrit à la connexion.
class AuthUser {
  const AuthUser({
    required this.id,
    required this.firstName,
    required this.lastName,
    required this.role,
    this.grantedPermissions,
  });

  final String id;
  final String firstName;
  final String lastName;
  final UserRole role;

  /// Droits envoyés par le serveur ; null pour une session ouverte avant qu'il ne les envoie.
  final Set<AdminPermission>? grantedPermissions;

  Set<AdminPermission> get permissions => grantedPermissions ?? AdminPermission.defaultsOf(role);
}

/// Session ouverte : jeton d'accès court (15 min) et refresh token à usage unique.
class Session {
  const Session({
    required this.accessToken,
    required this.refreshToken,
    required this.expiresAt,
    required this.user,
  });

  final String accessToken;
  final String refreshToken;
  final DateTime expiresAt;
  final AuthUser user;

  /// Vrai si le jeton d'accès expire dans moins de [margin] : mieux vaut le renouveler avant.
  bool expiresSoon(DateTime now, {Duration margin = const Duration(seconds: 30)}) =>
      !now.isBefore(expiresAt.subtract(margin));
}
