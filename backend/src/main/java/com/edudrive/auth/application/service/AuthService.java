package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.OAuthProvider;
import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtProperties;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.RolePermissions;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  /** Résultat d'une connexion ou d'un rafraîchissement. */
  public record Session(
      String accessToken,
      String refreshToken,
      long expiresInSeconds,
      UserAccount user,
      Set<Permission> permissions) {}

  /** Connexion : soit une session, soit (admin) un jeton d'étape pour le second facteur. */
  public record LoginOutcome(Session session, MfaChallengeIssuer.Issued challenge) {}

  private final UserAccounts users;
  private final PasswordVerifier passwords;
  private final JwtService jwt;
  private final JwtProperties properties;
  private final RefreshTokenService refreshTokens;
  private final LoginAttemptService attempts;
  private final OffHoursWatch offHours;
  private final MfaChallengeIssuer mfa;
  private final TotpService totp;
  private final AuthAudit audit;
  private final RolePermissions permissions;

  public AuthService(
      UserAccounts users,
      PasswordVerifier passwords,
      JwtService jwt,
      JwtProperties properties,
      RefreshTokenService refreshTokens,
      LoginAttemptService attempts,
      OffHoursWatch offHours,
      MfaChallengeIssuer mfa,
      TotpService totp,
      AuthAudit audit,
      RolePermissions permissions) {
    this.permissions = permissions;
    this.audit = audit;
    this.mfa = mfa;
    this.totp = totp;
    this.users = users;
    this.passwords = passwords;
    this.jwt = jwt;
    this.properties = properties;
    this.refreshTokens = refreshTokens;
    this.attempts = attempts;
    this.offHours = offHours;
  }

  /** Sans transaction globale : BCrypt est lent et ne doit pas retenir une connexion SQL. */
  public LoginOutcome login(String identifier, String password) {
    var user = users.findByIdentifier(identifier);
    boolean valid = passwords.matches(password, user);
    UserAccount account =
        attempts
            .register(user.map(UserAccount::id).orElse(null), valid)
            .orElseThrow(AuthService::invalidCredentials);
    return proceed(account);
  }

  /**
   * Identité déjà prouvée par un fournisseur tiers. Un compte bloqué après trop d'échecs le reste :
   * ce chemin ne contourne aucun refus de la connexion par mot de passe.
   */
  LoginOutcome loginWithProvider(UserAccount account, OAuthProvider provider) {
    if (attempts.locked(account)) {
      audit.loginFailed(account.id(), "TEMPORARILY_LOCKED");
      throw new ApiException(
          ApiException.Kind.UNAUTHENTICATED, "TEMPORARILY_LOCKED", "Trop d'échecs : réessayez plus tard.");
    }
    audit.providerAccepted(account, provider);
    return proceed(account);
  }

  /** Premier facteur accepté : refus selon le statut, étape TOTP pour un admin, ou session. */
  private LoginOutcome proceed(UserAccount account) {
    requireActive(account);
    // Admin : TOTP obligatoire (§3.4.1). Pas de session avant le second facteur.
    if (account.role() == UserRole.ADMIN) return new LoginOutcome(null, mfa.issue(account));
    var session = open(account);
    offHours.loggedIn(account); // signalement seulement, jamais bloquant
    return new LoginOutcome(session, null);
  }

  /** Le compte est relu : un changement de rôle ou une désactivation prend effet ici. */
  @Transactional(noRollbackFor = ApiException.class)
  public Session refresh(String refreshToken) {
    UUID userId = refreshTokens.consume(refreshToken);
    UserAccount user = users.findById(userId).orElseThrow(RefreshTokenService::invalid);
    requireActive(user);
    return open(user);
  }

  public void logout(String refreshToken) {
    refreshTokens.revoke(refreshToken);
  }

  /**
   * Seul point d'ouverture de session (connexion, second facteur, rafraîchissement, activation).
   * Un admin sans TOTP actif (réinitialisé, ou rôle donné depuis) n'en obtient jamais.
   */
  Session open(UserAccount user) {
    if (user.role() == UserRole.ADMIN && !totp.enabled(user.id()))
      throw new ApiException(
          ApiException.Kind.UNAUTHENTICATED,
          "TOTP_REQUIRED",
          "Double authentification requise : reconnectez-vous.");
    return new Session(
        jwt.createAccessToken(new AuthenticatedUser(user.id(), user.role())),
        refreshTokens.issue(user.id()),
        properties.accessTokenTtl().toSeconds(),
        user,
        permissions.of(user.role()));
  }

  /** L'état n'est révélé qu'après un premier facteur correct. */
  private static void requireActive(UserAccount user) {
    switch (user.status()) {
      case ACTIVE -> {}
      case PENDING -> throw refused("ACCOUNT_NOT_ACTIVATED", "Compte à activer avec le code reçu.");
      case LOCKED -> throw refused("ACCOUNT_LOCKED", "Compte verrouillé.");
      case DISABLED -> throw refused("ACCOUNT_DISABLED", "Compte désactivé.");
    }
  }

  /** Réponse unique, compte bloqué compris : sinon elle confirmerait qu'un compte existe. */
  private static ApiException invalidCredentials() {
    return new ApiException(
        ApiException.Kind.UNAUTHENTICATED,
        "INVALID_CREDENTIALS",
        "Identifiant ou mot de passe incorrect. Après plusieurs échecs, la connexion est bloquée"
            + " temporairement.");
  }

  private static ApiException refused(String code, String message) {
    return new ApiException(ApiException.Kind.FORBIDDEN, code, message);
  }
}
