package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.OAuthIdentity;
import com.edudrive.auth.domain.port.OAuthIdentities;
import com.edudrive.auth.domain.port.OAuthTokenVerifier;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.Reauthentication;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Un téléphone laissé ouvert ne suffit pas à détourner un compte. Aucun refus n'est un 401 : la session,
 * elle, reste valable.
 */
@Service
public class ReauthenticationService implements Reauthentication {
  /** Âge maximal de la connexion Google présentée. */
  static final Duration GOOGLE_MAX_AGE = Duration.ofMinutes(5);

  /** Décalage d'horloge toléré avec Google. */
  private static final Duration CLOCK_SKEW = Duration.ofMinutes(1);

  private final UserAccounts users;
  private final PasswordVerifier passwords;
  private final LoginAttemptService attempts;
  private final OAuthTokenVerifier google;
  private final OAuthIdentities identities;
  private final AuthAudit audit;
  private final Clock clock;

  public ReauthenticationService(
      UserAccounts users,
      PasswordVerifier passwords,
      LoginAttemptService attempts,
      OAuthTokenVerifier google,
      OAuthIdentities identities,
      AuthAudit audit,
      Clock clock) {
    this.users = users;
    this.passwords = passwords;
    this.attempts = attempts;
    this.google = google;
    this.identities = identities;
    this.audit = audit;
    this.clock = clock;
  }

  @Override
  public void require(UserAccount account, Proof proof) {
    if (users.hasPassword(account.id())) requirePassword(account, proof.password());
    else requireGoogle(account, proof.googleIdToken());
  }

  private void requirePassword(UserAccount account, String password) {
    if (password == null || password.isBlank())
      throw new ApiException(
          ApiException.Kind.INVALID,
          "PASSWORD_REQUIRED",
          "Mot de passe actuel exigé pour changer d'email ou de téléphone.",
          "currentPassword");
    boolean valid = passwords.matches(password, Optional.of(account));
    switch (attempts.confirm(
        account.id(), valid, reason -> audit.reauthenticationFailed(account.id(), reason))) {
      case ACCEPTED -> {}
      case REFUSED ->
          throw new ApiException(
              ApiException.Kind.INVALID,
              "INVALID_PASSWORD",
              "Mot de passe actuel incorrect.",
              "currentPassword");
      case LOCKED -> throw locked();
    }
  }

  private void requireGoogle(UserAccount account, String idToken) {
    if (idToken == null || idToken.isBlank())
      throw new ApiException(
          ApiException.Kind.INVALID,
          "GOOGLE_REAUTH_REQUIRED",
          "Ce compte n'a pas de mot de passe : se reconnecter avec Google.",
          "googleIdToken");
    if (attempts.locked(account)) {
      audit.reauthenticationFailed(account.id(), "TEMPORARILY_LOCKED");
      throw locked();
    }
    var identity = google.verify(idToken).filter(i -> recent(i.authenticatedAt()));
    if (identity.filter(i -> linkedTo(account, i)).isEmpty()) {
      audit.reauthenticationFailed(account.id(), "GOOGLE_REFUSED");
      throw new ApiException(
          ApiException.Kind.INVALID,
          "GOOGLE_REAUTH_FAILED",
          "Reconnexion refusée : se reconnecter maintenant avec le compte Google lié à ce profil.",
          "googleIdToken");
    }
  }

  private boolean linkedTo(UserAccount account, OAuthIdentity identity) {
    return identities
        .findUserId(identity.provider(), identity.subject())
        .filter(account.id()::equals)
        .isPresent();
  }

  private boolean recent(Instant authenticatedAt) {
    Instant now = clock.instant();
    return authenticatedAt != null
        && !authenticatedAt.isBefore(now.minus(GOOGLE_MAX_AGE))
        && !authenticatedAt.isAfter(now.plus(CLOCK_SKEW));
  }

  private static ApiException locked() {
    return new ApiException(
        ApiException.Kind.TOO_MANY_REQUESTS,
        "TEMPORARILY_LOCKED",
        "Trop d'échecs : réessayez plus tard.");
  }
}
