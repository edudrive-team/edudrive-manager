import 'dart:convert';

import '../../domain/entities/admin_permission.dart';
import '../../domain/entities/contacts.dart';
import '../../domain/entities/login_outcome.dart';
import '../../domain/entities/my_profile.dart';
import '../../domain/entities/paged.dart';
import '../../domain/entities/session.dart';
import '../../domain/entities/user_role.dart';
import 'json_read.dart';

/// `SessionView` : `{tokenType, accessToken, expiresIn, refreshToken, user}`.
class SessionModel {
  static Session fromJson(Map<String, dynamic> json, {required DateTime receivedAt}) {
    final user = json['user'] as Map<String, dynamic>;
    return Session(
      accessToken: str(json, 'accessToken'),
      refreshToken: str(json, 'refreshToken'),
      expiresAt: receivedAt.add(Duration(seconds: integer(json, 'expiresIn'))),
      user: AuthUser(
        id: str(user, 'id'),
        firstName: str(user, 'firstName'),
        lastName: str(user, 'lastName'),
        role: UserRole.fromApi(str(user, 'role')),
        grantedPermissions: _permissions(user),
      ),
    );
  }

  /// Format de stockage local (le stockage chiffré réel reste à brancher).
  static Map<String, dynamic> toStorage(Session s) => {
        'accessToken': s.accessToken,
        'refreshToken': s.refreshToken,
        'expiresAt': s.expiresAt.toUtc().toIso8601String(),
        'user': {
          'id': s.user.id,
          'firstName': s.user.firstName,
          'lastName': s.user.lastName,
          'role': s.user.role.apiName,
          if (s.user.grantedPermissions != null)
            'permissions': [for (final p in s.user.grantedPermissions!) p.apiName],
        },
      };

  static Set<AdminPermission>? _permissions(Map<String, dynamic> user) {
    final names = user['permissions'];
    return names is List<dynamic> ? AdminPermission.fromApi(names) : null;
  }

  static Session fromStorage(Map<String, dynamic> json) {
    final user = json['user'] as Map<String, dynamic>;
    return Session(
      accessToken: str(json, 'accessToken'),
      refreshToken: str(json, 'refreshToken'),
      expiresAt: instant(json, 'expiresAt'),
      user: AuthUser(
        id: str(user, 'id'),
        firstName: str(user, 'firstName'),
        lastName: str(user, 'lastName'),
        role: UserRole.fromApi(str(user, 'role')),
        grantedPermissions: _permissions(user),
      ),
    );
  }
}

/// Réponse de `/auth/login` et `/auth/oauth/google` : session, ou `MfaChallengeView` pour un administrateur.
class LoginOutcomeModel {
  static LoginOutcome fromJson(Map<String, dynamic> json, {required DateTime receivedAt}) {
    if (json['mfaRequired'] == true) {
      return SecondFactorRequired(MfaChallenge(
        token: str(json, 'challengeToken'),
        step: str(json, 'step') == 'TOTP_ENROLLMENT' ? SecondFactorStep.enrollment : SecondFactorStep.totp,
        expiresAt: receivedAt.add(Duration(seconds: integer(json, 'expiresIn'))),
      ));
    }
    return SignedIn(SessionModel.fromJson(json, receivedAt: receivedAt), accountCreated: json['accountCreated'] == true);
  }
}

/// `EnrollmentView` : le QR code arrive en data URI PNG base64.
class TotpEnrollmentModel {
  static TotpEnrollment fromJson(Map<String, dynamic> json) {
    final qr = str(json, 'qrCode');
    return TotpEnrollment(
      secret: str(json, 'secret'),
      otpauthUri: str(json, 'otpauthUri'),
      qrCodePng: base64Decode(qr.substring(qr.indexOf(',') + 1)),
    );
  }
}

/// Contacts en attente, présents dans le profil et les fiches.
PendingContacts pendingContacts(Map<String, dynamic> json) =>
    PendingContacts(email: optStr(json, 'pendingEmail'), phone: optStr(json, 'pendingPhone'));

class MyProfileModel {
  static MyProfile fromJson(Map<String, dynamic> json) {
    final student = json['student'] as Map<String, dynamic>?;
    return MyProfile(
      id: str(json, 'id'),
      role: UserRole.fromApi(str(json, 'role')),
      firstName: str(json, 'firstName'),
      lastName: str(json, 'lastName'),
      email: optStr(json, 'email'),
      phone: optStr(json, 'phone'),
      version: integer(json, 'version'),
      student: student == null
          ? null
          : StudentInfo(
              licenseCategory: str(student, 'licenseCategory'),
              status: StudentStatus.fromApi(str(student, 'status')),
              referentInstructorId: optStr(student, 'referentInstructorId'),
              licenseCategoryLocked: student['licenseCategoryLocked'] == true,
            ),
      photoPath: optStr(json, 'photoPath'),
      pending: pendingContacts(json),
      hasPassword: json['hasPassword'] != false,
    );
  }
}

/// `PageView` générique de l'API.
Paged<T> pagedFromJson<T>(Map<String, dynamic> json, T Function(Map<String, dynamic>) item) => Paged(
      items: objects(json, 'items').map(item).toList(),
      total: integer(json, 'total'),
      page: integer(json, 'page'),
      size: integer(json, 'size'),
    );
