package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.model.OneTimeCode;
import com.edudrive.auth.domain.port.CodeSender.Channel;
import com.edudrive.auth.domain.port.CodeSender.CodeMessage;
import com.edudrive.auth.domain.port.OneTimeCodeRepository;
import com.edudrive.security.CodeProperties;
import com.edudrive.security.JwtProperties;
import com.edudrive.users.domain.model.UserAccount;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Codes à 6 chiffres. L'appelant doit avoir verrouillé la ligne du compte (findForUpdate) : c'est ce
 * qui rend exacts les compteurs d'essais et d'envois.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OneTimeCodeService {
  private static final String HMAC = "HmacSHA256";

  private final OneTimeCodeRepository codes;
  private final CodeProperties properties;
  private final ApplicationEventPublisher events;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();
  private final byte[] key;

  public OneTimeCodeService(
      OneTimeCodeRepository codes,
      CodeProperties properties,
      JwtProperties secrets,
      ApplicationEventPublisher events,
      Clock clock) {
    this.codes = codes;
    this.properties = properties;
    this.events = events;
    this.clock = clock;
    // Clé dérivée, distincte de celle qui signe les JWT.
    this.key = hmac(secrets.secret().getBytes(StandardCharsets.UTF_8), "edudrive-one-time-code");
  }

  /** Faux si un code vient d'être envoyé ou si le plafond quotidien est atteint. */
  public boolean canIssue(UUID userId, CodePurpose purpose) {
    // Un code envoyé après T expire après T + durée de validité.
    Instant expiryIfSentNow = clock.instant().plus(properties.ttl());
    return codes.countExpiringAfter(
                userId, purpose, expiryIfSentNow.minus(properties.resendDelay()))
            == 0
        && codes.countExpiringAfter(userId, purpose, expiryIfSentNow.minus(Duration.ofDays(1)))
            < properties.maxPerDay();
  }

  /** Remplace le code précédent et demande l'envoi du nouveau après le commit. */
  public void issue(UserAccount user, CodePurpose purpose) {
    Instant now = clock.instant();
    String code = String.format("%06d", random.nextInt(1_000_000));
    UUID id = UUID.randomUUID();
    Instant expiresAt = now.plus(properties.ttl());
    codes.closeAll(user.id(), purpose, now);
    codes.save(new OneTimeCode(id, user.id(), purpose, hash(id, code), expiresAt, 0));
    boolean byEmail = user.email() != null;
    events.publishEvent(
        new CodeMessage(
            purpose,
            byEmail ? Channel.EMAIL : Channel.SMS,
            byEmail ? user.email() : user.phone(),
            user.firstName(),
            code,
            expiresAt));
  }

  /** Vérifie et consomme le code. Un échec compte pour un essai, quel que soit le facteur faux. */
  public boolean consume(UUID userId, CodePurpose purpose, String code, boolean otherFactorValid) {
    Instant now = clock.instant();
    var current =
        codes
            .findCurrent(userId, purpose)
            .filter(c -> c.isUsable(now, properties.maxAttempts()));
    if (current.isEmpty()) return false;
    boolean codeValid =
        MessageDigest.isEqual(
            hash(current.get().id(), code).getBytes(StandardCharsets.US_ASCII),
            current.get().codeHash().getBytes(StandardCharsets.US_ASCII));
    if (!codeValid || !otherFactorValid) {
      codes.addFailedAttempt(current.get().id());
      return false;
    }
    codes.closeAll(userId, purpose, now);
    return true;
  }

  /**
   * HMAC et non simple SHA-256 : il n'existe qu'un million de codes, un hachage sans clé serait
   * retrouvé instantanément par quelqu'un qui aurait copié la base.
   */
  private String hash(UUID id, String code) {
    return HexFormat.of().formatHex(hmac(key, id + ":" + code));
  }

  private static byte[] hmac(byte[] key, String text) {
    try {
      Mac mac = Mac.getInstance(HMAC);
      mac.init(new SecretKeySpec(key, HMAC));
      return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException impossible) {
      throw new IllegalStateException(impossible);
    }
  }
}
