package com.edudrive.auth.domain.model;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Mot de passe à usage unique basé sur le temps (RFC 6238, HMAC-SHA1, pas de 30 s), compatible
 * avec Google Authenticator, Authy et Microsoft Authenticator.
 */
public final class Totp {
  public static final int PERIOD_SECONDS = 30;
  public static final int DIGITS = 6;
  /** Tolérance d'un pas avant/après : décalage d'horloge du téléphone. */
  public static final int WINDOW = 1;

  private Totp() {}

  public static long stepAt(Instant time) {
    return Math.floorDiv(time.getEpochSecond(), PERIOD_SECONDS);
  }

  /** Code du pas donné (RFC 4226 §5.3 : troncature dynamique). */
  public static String code(byte[] secret, long step, int digits) {
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(secret, "HmacSHA1"));
      byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
      int offset = h[h.length - 1] & 0x0F;
      int binary =
          ((h[offset] & 0x7F) << 24)
              | ((h[offset + 1] & 0xFF) << 16)
              | ((h[offset + 2] & 0xFF) << 8)
              | (h[offset + 3] & 0xFF);
      int otp = binary % (int) Math.pow(10, digits);
      return String.format("%0" + digits + "d", otp);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Pas correspondant au code, dans la fenêtre de tolérance et strictement après le dernier pas
   * accepté (anti-rejeu) ; vide sinon.
   */
  public static OptionalLong match(byte[] secret, String code, Instant now, Long lastAcceptedStep) {
    if (code == null || !code.matches("\\d{" + DIGITS + "}")) return OptionalLong.empty();
    long current = stepAt(now);
    for (long step = current - WINDOW; step <= current + WINDOW; step++) {
      if (lastAcceptedStep != null && step <= lastAcceptedStep) continue;
      if (java.security.MessageDigest.isEqual(
          code(secret, step, DIGITS).getBytes(), code.getBytes())) return OptionalLong.of(step);
    }
    return OptionalLong.empty();
  }
}
