package com.edudrive.auth.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.auth.domain.model.OAuthProvider;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserStatus;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Traces d'authentification (cahier §3.4.1), sans mot de passe, jeton ni identifiant saisi. */
@Component
public class AuthAudit {
  private final AuditTrail trail;

  public AuthAudit(AuditTrail trail) {
    this.trail = trail;
  }

  void passwordAccepted(UserAccount user) {
    if (user.status() == UserStatus.ACTIVE) record(user.id(), "LOGIN_SUCCESS", user.id(), null);
    else record(null, "LOGIN_REFUSED", user.id(), Map.of("status", user.status().name()));
  }

  void providerAccepted(UserAccount user, OAuthProvider provider) {
    if (user.status() == UserStatus.ACTIVE)
      record(user.id(), "LOGIN_SUCCESS", user.id(), Map.of("provider", provider.name()));
    else
      record(
          null,
          "LOGIN_REFUSED",
          user.id(),
          Map.of("status", user.status().name(), "provider", provider.name()));
  }

  void oauthLinked(UUID userId, OAuthProvider provider) {
    record(userId, "OAUTH_LINKED", userId, Map.of("provider", provider.name()));
  }

  /** userId null : aucun compte ne correspond. Auteur toujours vide, car il n'est pas prouvé. */
  void loginFailed(UUID userId, String reason) {
    record(null, "LOGIN_FAILED", userId, Map.of("reason", reason));
  }

  /** Identité redemandée à un utilisateur connecté. Auteur vide : c'est justement lui qui n'est pas prouvé. */
  void reauthenticationFailed(UUID userId, String reason) {
    record(null, "REAUTHENTICATION_FAILED", userId, Map.of("reason", reason));
  }

  void accountLocked(UUID userId, int attempts, Instant until) {
    record(
        null,
        "ACCOUNT_LOCKED",
        userId,
        Map.of("failedAttempts", attempts, "lockedUntil", until.toString()));
  }

  void registered(UUID userId) {
    record(null, "ACCOUNT_REGISTERED", userId, null);
  }

  void activated(UUID userId) {
    record(userId, "ACCOUNT_ACTIVATED", userId, null);
  }

  /** Mot de passe choisi depuis le lien envoyé par l'école. */
  void invitationAccepted(UUID userId) {
    record(userId, "ACCOUNT_ACTIVATED", userId, Map.of("via", "INVITATION"));
  }

  /** Renvoyée par une inscription en ligne avec le même contact, donc sans auteur connu. */
  void invitationResent(UUID userId) {
    record(null, "INVITATION_SENT", userId, null);
  }

  void activationFailed(UUID userId) {
    record(null, "ACTIVATION_FAILED", userId, null);
  }

  void registrationCancelled(UUID userId) {
    record(null, "REGISTRATION_CANCELLED", userId, null);
  }

  void passwordReset(UUID userId) {
    record(userId, "PASSWORD_RESET", userId, null);
  }

  void passwordResetFailed(UUID userId) {
    record(null, "PASSWORD_RESET_FAILED", userId, null);
  }

  void passwordChanged(UUID userId) {
    record(userId, "PASSWORD_CHANGED", userId, null);
  }

  void passwordChangeFailed(UUID userId, String reason) {
    record(userId, "PASSWORD_CHANGE_FAILED", userId, Map.of("reason", reason));
  }

  void totpEnrolled(UUID userId) {
    record(userId, "TOTP_ENROLLED", userId, null);
  }

  void totpFailed(UUID userId) {
    record(null, "TOTP_FAILED", userId, null);
  }

  void recoveryCodeUsed(UUID userId, int remaining) {
    record(userId, "RECOVERY_CODE_USED", userId, Map.of("remaining", remaining));
  }

  void mfaVerified(UUID userId, String method) {
    record(userId, "MFA_VERIFIED", userId, Map.of("method", method));
  }

  void recoveryCodesRegenerated(UUID userId) {
    record(userId, "RECOVERY_CODES_REGENERATED", userId, null);
  }

  void totpReset(UUID actor, UUID userId) {
    record(actor, "TOTP_RESET", userId, null);
  }

  void loggedOut(UUID userId) {
    record(userId, "LOGOUT", userId, null);
  }

  void refreshTokenReused(UUID userId) {
    record(null, "REFRESH_TOKEN_REUSED", userId, null);
  }

  private void record(UUID actor, String action, UUID userId, Map<String, Object> details) {
    trail.record(
        new AuditEntry(
            actor,
            "AUTH",
            action,
            "USER",
            userId == null ? null : userId.toString(),
            null,
            details));
  }
}
