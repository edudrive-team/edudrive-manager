package com.edudrive.security;

import static org.assertj.core.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class SecretCipherTests {
  private static SecretCipher cipher(String key) {
    return new SecretCipher(new TotpProperties(key, "EduDrive"));
  }

  private final SecretCipher cipher = cipher("cle-de-test-suffisamment-longue-0123456789");
  private final byte[] secret = "secret-totp".getBytes(StandardCharsets.UTF_8);

  @Test
  void roundTripsWithoutStoringThePlainSecret() {
    String stored = cipher.encrypt(secret);
    assertThat(stored).startsWith("v1:").doesNotContain("secret-totp");
    assertThat(cipher.decrypt(stored)).isEqualTo(secret);
  }

  @Test
  void eachEncryptionUsesAFreshIv() {
    assertThat(cipher.encrypt(secret)).isNotEqualTo(cipher.encrypt(secret));
  }

  @Test
  void aModifiedValueIsRefused() {
    byte[] raw = Base64.getDecoder().decode(cipher.encrypt(secret).substring(3));
    raw[raw.length - 1] ^= 1;
    String tampered = "v1:" + Base64.getEncoder().encodeToString(raw);
    assertThatIllegalStateException().isThrownBy(() -> cipher.decrypt(tampered));
  }

  @Test
  void anotherKeyCannotDecrypt() {
    String stored = cipher.encrypt(secret);
    assertThatIllegalStateException()
        .isThrownBy(() -> cipher("une-autre-cle-tout-aussi-longue-9876543210").decrypt(stored));
  }

  @Test
  void fingerprintsDependOnTheKey() {
    assertThat(cipher.fingerprint("ABCD")).hasSize(64).isEqualTo(cipher.fingerprint("ABCD"));
    assertThat(cipher("une-autre-cle-tout-aussi-longue-9876543210").fingerprint("ABCD"))
        .isNotEqualTo(cipher.fingerprint("ABCD"));
  }
}
