package com.edudrive.packages.domain.model;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PackageHoldTests {
  private static final Instant NOW = Instant.parse("2030-01-04T11:00:00Z");
  private final PackageHold open =
      PackageHold.open(UUID.randomUUID(), UUID.randomUUID(), 60, true, NOW.minusSeconds(3600));

  @Test
  void openHoldKeepsTheOverdraftAuthorization() {
    assertThat(open.status()).isEqualTo(PackageHold.Status.HELD);
    assertThat(open.overdraftAuthorized()).isTrue();
    assertThat(open.closedAt()).isNull();
  }

  @Test
  void releaseAndSettleCloseTheHold() {
    var released = open.release(NOW);
    assertThat(released.status()).isEqualTo(PackageHold.Status.RELEASED);
    assertThat(released.settledMinutes()).isNull();
    assertThat(released.closedAt()).isEqualTo(NOW);

    var settled = open.settle(45, NOW);
    assertThat(settled.status()).isEqualTo(PackageHold.Status.SETTLED);
    assertThat(settled.settledMinutes()).isEqualTo(45);
  }

  @Test
  void aHoldIsClosedOnlyOnce() {
    for (var closed : new PackageHold[] {open.release(NOW), open.settle(60, NOW)}) {
      assertThatThrownBy(() -> closed.release(NOW))
          .isInstanceOfSatisfying(PackageRuleException.class,
              e -> assertThat(e.getCode()).isEqualTo("LESSON_ALREADY_CLOSED"));
      assertThatThrownBy(() -> closed.settle(60, NOW)).isInstanceOf(PackageRuleException.class);
    }
  }
}
