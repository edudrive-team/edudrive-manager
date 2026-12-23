package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.MfaChallenge;
import com.edudrive.auth.domain.port.MfaChallenges;
import com.edudrive.users.domain.model.UserAccount;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Jeton d'étape remis après le mot de passe de l'admin : aléatoire, 5 minutes, stocké haché. */
@Component
public class MfaChallengeIssuer {
  public static final Duration TTL = Duration.ofMinutes(5);

  /** Ce que le client reçoit : le jeton et l'étape attendue. */
  public record Issued(String token, MfaChallenge.Purpose purpose, long expiresInSeconds) {}

  private final MfaChallenges challenges;
  private final TotpService totp;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  public MfaChallengeIssuer(MfaChallenges challenges, TotpService totp, Clock clock) {
    this.challenges = challenges;
    this.totp = totp;
    this.clock = clock;
  }

  public Issued issue(UserAccount user) {
    var purpose = totp.enabled(user.id()) ? MfaChallenge.Purpose.VERIFY : MfaChallenge.Purpose.ENROLL;
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant now = clock.instant();
    challenges.create(new MfaChallenge(UUID.randomUUID(), user.id(), purpose, now.plus(TTL), null), hash(token), now);
    return new Issued(token, purpose, TTL.toSeconds());
  }

  static String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
