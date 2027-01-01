package com.edudrive.auth.application.service;

import com.edudrive.security.LoginProperties;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Compte les échecs et décide du blocage temporaire. */
@Service
public class LoginAttemptService {
  private final UserAccounts users;
  private final AuthAudit audit;
  private final LoginProperties properties;
  private final Clock clock;

  public LoginAttemptService(
      UserAccounts users, AuthAudit audit, LoginProperties properties, Clock clock) {
    this.users = users;
    this.audit = audit;
    this.properties = properties;
    this.clock = clock;
  }

  /**
   * Enregistre une tentative et renvoie le compte si elle est acceptée. Le compte est relu sous
   * verrou : des essais simultanés sont tous comptés, et un bon mot de passe arrivé après le blocage
   * est refusé.
   */
  @Transactional
  public Optional<UserAccount> register(UUID userId, boolean passwordValid) {
    var found = userId == null ? Optional.<UserAccount>empty() : users.findForUpdate(userId);
    if (found.isEmpty()) {
      audit.loginFailed(null, "UNKNOWN_ACCOUNT");
      return Optional.empty();
    }
    UserAccount user = found.get();
    LoginGuard guard = user.loginGuard();
    Instant now = clock.instant();

    if (guard.isLocked(now)) {
      audit.loginFailed(userId, "TEMPORARILY_LOCKED");
      return Optional.empty();
    }
    if (!passwordValid) {
      LoginGuard next = guard.fail(now, properties.maxAttempts(), properties.lockDuration());
      users.saveLoginGuard(userId, next);
      audit.loginFailed(userId, "BAD_PASSWORD");
      if (next.isLocked(now)) audit.accountLocked(userId, next.failedAttempts(), next.lockedUntil());
      return Optional.empty();
    }
    // Admin : le compteur n'est remis à zéro qu'après le second facteur. Sinon un attaquant qui
    // connaît le mot de passe aurait 4 essais de code TOTP à chaque nouvelle connexion, sans fin.
    if (!guard.equals(LoginGuard.CLEAR) && user.role() != UserRole.ADMIN)
      users.saveLoginGuard(userId, LoginGuard.CLEAR);
    audit.passwordAccepted(user);
    return found;
  }

  /**
   * Mauvais code TOTP ou de secours, ou mauvais mot de passe d'activation : compte dans les mêmes 5
   * échecs / 15 minutes. Vrai si le compte est maintenant bloqué.
   */
  @Transactional
  public boolean failed(UUID userId) {
    var user = users.findForUpdate(userId);
    if (user.isEmpty()) return false;
    Instant now = clock.instant();
    LoginGuard next =
        user.get().loginGuard().fail(now, properties.maxAttempts(), properties.lockDuration());
    users.saveLoginGuard(userId, next);
    if (!next.isLocked(now)) return false;
    audit.accountLocked(userId, next.failedAttempts(), next.lockedUntil());
    return true;
  }

  public enum Confirmation {
    ACCEPTED,
    REFUSED,
    LOCKED
  }

  /**
   * Mot de passe redemandé à un utilisateur déjà connecté : mêmes essais et même blocage que la
   * connexion, sans ouvrir de session. onFailure reçoit le motif à auditer.
   */
  @Transactional
  public Confirmation confirm(UUID userId, boolean passwordValid, Consumer<String> onFailure) {
    var user = users.findForUpdate(userId).orElseThrow();
    if (locked(user)) {
      onFailure.accept("TEMPORARILY_LOCKED");
      return Confirmation.LOCKED;
    }
    if (!passwordValid) {
      onFailure.accept("BAD_PASSWORD");
      return failed(userId) ? Confirmation.LOCKED : Confirmation.REFUSED;
    }
    // Admin : seul le second facteur remet le compteur à zéro, comme à la connexion.
    if (user.role() != UserRole.ADMIN) succeeded(userId);
    return Confirmation.ACCEPTED;
  }

  /**
   * Essai d'un code TOTP ou de secours. Le code n'est regardé que compte verrouillé et non bloqué : des
   * requêtes simultanées n'obtiennent pas plus d'essais que les autres.
   */
  @Transactional
  public Confirmation attempt(UUID userId, BooleanSupplier code) {
    if (locked(users.findForUpdate(userId).orElseThrow())) return Confirmation.LOCKED;
    if (code.getAsBoolean()) return Confirmation.ACCEPTED;
    return failed(userId) ? Confirmation.LOCKED : Confirmation.REFUSED;
  }

  /** Connexion complète ou compte activé : le compteur repart de zéro. */
  @Transactional
  public void succeeded(UUID userId) {
    users.findForUpdate(userId)
        .filter(user -> !user.loginGuard().equals(LoginGuard.CLEAR))
        .ifPresent(user -> users.saveLoginGuard(userId, LoginGuard.CLEAR));
  }

  /** Vrai si le compte est bloqué en ce moment. */
  public boolean locked(UserAccount user) {
    return user.loginGuard().isLocked(clock.instant());
  }
}
