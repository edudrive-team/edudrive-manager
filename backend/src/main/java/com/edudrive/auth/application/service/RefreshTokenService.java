package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.RefreshToken;
import com.edudrive.auth.domain.port.RefreshTokenRepository;
import com.edudrive.security.ApiException;
import com.edudrive.security.JwtProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Jetons de rafraîchissement : aléatoires, à usage unique et révocables. */
@Service
public class RefreshTokenService {
  private final RefreshTokenRepository tokens;
  private final AuthAudit audit;
  private final JwtProperties properties;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public RefreshTokenService(
      RefreshTokenRepository tokens, AuthAudit audit, JwtProperties properties, Clock clock) {
    this.tokens = tokens;
    this.audit = audit;
    this.properties = properties;
    this.clock = clock;
  }

  /** Renvoie la valeur en clair, remise une seule fois au client. */
  @Transactional
  public String issue(UUID userId) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    tokens.save(
        new RefreshToken(
            UUID.randomUUID(),
            userId,
            hash(value),
            clock.instant().plus(properties.refreshTokenTtl()),
            null));
    return value;
  }

  /**
   * Consomme un jeton et renvoie son propriétaire. Un jeton déjà utilisé trahit une copie : toutes
   * les sessions du compte sont fermées. noRollbackFor conserve cette révocation malgré le refus.
   */
  @Transactional(noRollbackFor = ApiException.class)
  public UUID consume(String value) {
    var now = clock.instant();
    RefreshToken token = tokens.findForUpdate(hash(value)).orElseThrow(RefreshTokenService::invalid);
    if (token.isRevoked()) {
      tokens.revokeAllOfUser(token.userId(), now);
      audit.refreshTokenReused(token.userId());
      throw invalid();
    }
    if (token.isExpired(now)) throw invalid();
    tokens.revoke(token.id(), now);
    return token.userId();
  }

  /** Sans effet si le jeton est inconnu ou déjà révoqué. */
  @Transactional
  public void revoke(String value) {
    tokens
        .findForUpdate(hash(value))
        .filter(t -> !t.isRevoked())
        .ifPresent(
            t -> {
              tokens.revoke(t.id(), clock.instant());
              audit.loggedOut(t.userId());
            });
  }

  /** Ferme toutes les sessions du compte, par exemple après un changement de mot de passe. */
  @Transactional
  public void revokeAll(UUID userId) {
    tokens.revokeAllOfUser(userId, clock.instant());
  }

  /** SHA-256 suffit ici : le jeton porte 256 bits aléatoires, contrairement à un mot de passe. */
  private static String hash(String value) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible);
    }
  }

  static ApiException invalid() {
    return new ApiException(
        ApiException.Kind.UNAUTHENTICATED,
        "INVALID_REFRESH_TOKEN",
        "Session expirée ou invalide : se reconnecter.");
  }
}
