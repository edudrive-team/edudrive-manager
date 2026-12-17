package com.edudrive.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Chiffrement AES-256-GCM des secrets stockés en base (secret TOTP). GCM chiffre et authentifie :
 * une valeur modifiée en base est refusée au déchiffrement. Format : "v1:" + base64(iv | chiffré).
 */
@Component
public class SecretCipher {
  private static final String PREFIX = "v1:";
  private static final int IV_BYTES = 12;
  private static final int TAG_BITS = 128;

  private final SecretKeySpec key;
  private final byte[] hashKey;
  private final SecureRandom random = new SecureRandom();

  public SecretCipher(TotpProperties properties) {
    byte[] material = properties.encryptionKey().getBytes(StandardCharsets.UTF_8);
    // Deux clés séparées tirées du même réglage : chiffrement et empreintes (codes de secours).
    this.key = new SecretKeySpec(hmac(material, "edudrive-totp-encryption"), "AES");
    this.hashKey = hmac(material, "edudrive-totp-recovery");
  }

  public String encrypt(byte[] plain) {
    try {
      byte[] iv = new byte[IV_BYTES];
      random.nextBytes(iv); // IV unique à chaque chiffrement : exigence de GCM
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      byte[] sealed = cipher.doFinal(plain);
      return PREFIX
          + Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Chiffrement impossible", e);
    }
  }

  public byte[] decrypt(String stored) {
    if (stored == null || !stored.startsWith(PREFIX))
      throw new IllegalStateException("Secret chiffré illisible");
    try {
      byte[] all = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
      return cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES);
    } catch (GeneralSecurityException | IllegalArgumentException e) {
      throw new IllegalStateException("Secret chiffré altéré ou mauvaise clé", e);
    }
  }

  /** Empreinte à clé (HMAC-SHA256, hexadécimal) pour les codes de secours. */
  public String fingerprint(String value) {
    return java.util.HexFormat.of().formatHex(hmac(hashKey, value));
  }

  private static byte[] hmac(byte[] key, String text) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      return mac.doFinal(text.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Comparaison en temps constant. */
  public static boolean same(String a, String b) {
    return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }
}
