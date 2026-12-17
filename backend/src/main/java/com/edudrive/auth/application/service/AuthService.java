package com.edudrive.auth.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtProperties;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  /** Résultat d'une connexion ou d'un rafraîchissement. */
  public record Session(
      String accessToken, String refreshToken, long expiresInSeconds, UserAccount user) {}

  private final UserAccounts users;
  private final PasswordEncoder passwords;
  private final JwtService jwt;
  private final JwtProperties properties;
  private final RefreshTokenService refreshTokens;
  private final String unknownUserHash;

  public AuthService(
      UserAccounts users,
      PasswordEncoder passwords,
      JwtService jwt,
      JwtProperties properties,
      RefreshTokenService refreshTokens) {
    this.users = users;
    this.passwords = passwords;
    this.jwt = jwt;
    this.properties = properties;
    this.refreshTokens = refreshTokens;
    this.unknownUserHash = passwords.encode(UUID.randomUUID().toString());
  }

  /** Sans transaction globale : BCrypt est lent et ne doit pas retenir une connexion SQL. */
  public Session login(String identifier, String password) {
    var user = users.findByIdentifier(identifier);
    // Compte inconnu : même calcul et même réponse, pour ne pas révéler quels comptes existent.
    boolean valid =
        passwords.matches(password, user.map(UserAccount::passwordHash).orElse(unknownUserHash));
    if (user.isEmpty() || !valid)
      throw new ApiException(
          ApiException.Kind.UNAUTHENTICATED,
          "INVALID_CREDENTIALS",
          "Identifiant ou mot de passe incorrect.");
    requireActive(user.get());
    return open(user.get());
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

  private Session open(UserAccount user) {
    return new Session(
        jwt.createAccessToken(new AuthenticatedUser(user.id(), user.role())),
        refreshTokens.issue(user.id()),
        properties.accessTokenTtl().toSeconds(),
        user);
  }

  /** L'état n'est révélé qu'après un mot de passe correct. */
  private static void requireActive(UserAccount user) {
    switch (user.status()) {
      case ACTIVE -> {}
      case PENDING -> throw refused("ACCOUNT_NOT_ACTIVATED", "Compte à activer avec le code reçu.");
      case LOCKED -> throw refused("ACCOUNT_LOCKED", "Compte verrouillé.");
      case DISABLED -> throw refused("ACCOUNT_DISABLED", "Compte désactivé.");
    }
  }

  private static ApiException refused(String code, String message) {
    return new ApiException(ApiException.Kind.FORBIDDEN, code, message);
  }
}
