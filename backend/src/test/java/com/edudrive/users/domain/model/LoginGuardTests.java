package com.edudrive.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class LoginGuardTests {
  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");
  private static final Duration LOCK = Duration.ofMinutes(15);

  private static LoginGuard failures(int count) {
    var guard = LoginGuard.CLEAR;
    for (int i = 0; i < count; i++) guard = guard.fail(NOW, 5, LOCK);
    return guard;
  }

  @Test
  void locksAtTheFifthFailureOnly() {
    assertThat(failures(4).isLocked(NOW)).isFalse();
    assertThat(failures(5)).isEqualTo(new LoginGuard(5, NOW.plus(LOCK)));
  }

  @Test
  void unlocksExactlyAfterFifteenMinutes() {
    var guard = failures(5);
    assertThat(guard.isLocked(NOW.plus(LOCK).minusMillis(1))).isTrue();
    assertThat(guard.isLocked(NOW.plus(LOCK))).isFalse();
  }

  @Test
  void failuresDuringTheLockDoNotExtendIt() {
    var guard = failures(5);
    assertThat(guard.fail(NOW.plusSeconds(600), 5, LOCK)).isEqualTo(guard);
  }

  @Test
  void countingRestartsAfterAnExpiredLock() {
    assertThat(failures(5).fail(NOW.plus(LOCK), 5, LOCK)).isEqualTo(new LoginGuard(1, null));
  }
}
