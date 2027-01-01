import 'dart:typed_data';

import 'session.dart';

/// Résultat d'une connexion par mot de passe ou avec Google.
sealed class LoginOutcome {
  const LoginOutcome();
}

/// Session ouverte (élève, moniteur, secrétaire).
class SignedIn extends LoginOutcome {
  const SignedIn(this.session, {this.accountCreated = false});

  final Session session;

  /// Compte élève créé par une première connexion Google : la catégorie reste à choisir.
  final bool accountCreated;
}

/// Administrateur : le second facteur TOTP est obligatoire avant toute session (§3.4.1).
class SecondFactorRequired extends LoginOutcome {
  const SecondFactorRequired(this.challenge);

  final MfaChallenge challenge;
}

enum SecondFactorStep {
  /// Donner le code de l'application d'authentification (ou un code de secours).
  totp,

  /// Première connexion : activer d'abord le TOTP (QR code).
  enrollment,
}

/// Jeton d'étape remis après le mot de passe : 5 minutes, usage unique.
class MfaChallenge {
  const MfaChallenge({required this.token, required this.step, required this.expiresAt});

  final String token;
  final SecondFactorStep step;
  final DateTime expiresAt;
}

/// Secret et QR code à scanner pour activer le TOTP.
class TotpEnrollment {
  const TotpEnrollment({required this.secret, required this.otpauthUri, required this.qrCodePng});

  /// À saisir à la main si le QR code ne peut pas être scanné.
  final String secret;
  final String otpauthUri;
  final Uint8List qrCodePng;
}

/// TOTP activé : session prête (ouverte par `EnrollTotp.finish`), codes de secours à montrer
/// une seule fois.
class EnrollmentCompleted {
  const EnrollmentCompleted({required this.session, required this.recoveryCodes});

  final Session session;
  final List<String> recoveryCodes;
}

class TotpStatus {
  const TotpStatus({required this.enabled, required this.remainingRecoveryCodes});

  final bool enabled;
  final int remainingRecoveryCodes;
}
