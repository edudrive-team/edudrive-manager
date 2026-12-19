package com.edudrive.auth.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TotpTests {
  /** Secret des vecteurs de test officiels de la RFC 6238 (annexe B, SHA-1). */
  private static final byte[] RFC_SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

  @Test
  void matchesTheOfficialRfc6238TestVectors() {
    long[][] vectors = {
      {59L, 94287082L}, {1111111109L, 7081804L}, {1111111111L, 14050471L},
      {1234567890L, 89005924L}, {2000000000L, 69279037L}, {20000000000L, 65353130L}
    };
    for (long[] v : vectors)
      assertThat(Totp.code(RFC_SECRET, Totp.stepAt(Instant.ofEpochSecond(v[0])), 8))
          .isEqualTo(String.format("%08d", v[1]));
  }

  @Test
  void base32MatchesTheAuthenticatorFormat() {
    assertThat(Base32.encode(RFC_SECRET)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
    assertThat(Base32.decode("gezd gnbv gy3t qojq gezd gnbv gy3t qojq")).isEqualTo(RFC_SECRET);
  }

  @Test
  void acceptsOneStepOfClockDriftButNotMore() {
    Instant now = Instant.ofEpochSecond(1_800_000_000L);
    long step = Totp.stepAt(now);
    for (long s = step - 1; s <= step + 1; s++)
      assertThat(Totp.match(RFC_SECRET, Totp.code(RFC_SECRET, s, 6), now, null)).hasValue(s);
    assertThat(Totp.match(RFC_SECRET, Totp.code(RFC_SECRET, step - 2, 6), now, null)).isEmpty();
    assertThat(Totp.match(RFC_SECRET, Totp.code(RFC_SECRET, step + 2, 6), now, null)).isEmpty();
  }

  @Test
  void aCodeAlreadyAcceptedCannotBeReplayed() {
    Instant now = Instant.ofEpochSecond(1_800_000_000L);
    long step = Totp.stepAt(now);
    String code = Totp.code(RFC_SECRET, step, 6);
    assertThat(Totp.match(RFC_SECRET, code, now, step)).isEmpty();
    assertThat(Totp.match(RFC_SECRET, Totp.code(RFC_SECRET, step - 1, 6), now, step)).isEmpty();
  }

  @Test
  void malformedCodesAreRefused() {
    Instant now = Instant.ofEpochSecond(1_800_000_000L);
    for (String bad : new String[] {null, "", "12345", "1234567", "12a456", " 123456"})
      assertThat(Totp.match(RFC_SECRET, bad, now, null)).isEmpty();
  }
}
