package com.edudrive.packages.domain.model;

import static org.assertj.core.api.Assertions.*;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StudentPackageTests {
  private static final LocalDate TODAY = LocalDate.of(2030, 1, 10);
  private static final AlertThresholds LIMITS = new AlertThresholds(120, 14);

  private static StudentPackage pkg(int total, int held, int consumed, LocalDate expires) {
    return new StudentPackage(
        UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), PackageStatus.ACTIVE,
        TODAY.minusDays(30), expires, total, held, consumed, 2, 0, 0);
  }

  @Test
  void availableIsTotalMinusHeldMinusConsumed() {
    assertThat(pkg(1200, 60, 300, TODAY.plusDays(90)).availableMinutes()).isEqualTo(840);
  }

  @Test
  void effectiveStatusFollowsDateAndBalance() {
    assertThat(pkg(600, 0, 0, TODAY).effectiveStatus(TODAY)).isEqualTo(PackageStatus.ACTIVE);
    assertThat(pkg(600, 0, 0, TODAY.minusDays(1)).effectiveStatus(TODAY))
        .isEqualTo(PackageStatus.EXPIRED);
    assertThat(pkg(600, 60, 540, TODAY.plusDays(9)).effectiveStatus(TODAY))
        .isEqualTo(PackageStatus.EXHAUSTED);
  }

  @Test
  void alertsForLowBalanceAndCloseExpiry() {
    assertThat(pkg(1200, 0, 0, TODAY.plusDays(90)).alerts(TODAY, LIMITS)).isEmpty();
    assertThat(pkg(1200, 0, 1080, TODAY.plusDays(90)).alerts(TODAY, LIMITS))
        .containsExactly(PackageAlert.LOW_BALANCE);
    assertThat(pkg(1200, 0, 0, TODAY.plusDays(14)).alerts(TODAY, LIMITS))
        .containsExactly(PackageAlert.EXPIRING_SOON);
    assertThat(pkg(1200, 0, 0, TODAY.plusDays(15)).alerts(TODAY, LIMITS)).isEmpty();
    assertThat(pkg(1200, 0, 0, TODAY.minusDays(1)).alerts(TODAY, LIMITS))
        .containsExactly(PackageAlert.EXPIRED);
  }

  @Test
  void adjustmentCannotRemoveMinutesAlreadyUsedOrHeld() {
    var p = pkg(600, 60, 300, TODAY.plusDays(30));
    assertThat(p.adjust(-240).totalMinutes()).isEqualTo(360);
    assertThatThrownBy(() -> p.adjust(-241))
        .isInstanceOfSatisfying(
            PackageRuleException.class,
            e -> assertThat(e.getCode()).isEqualTo("ADJUSTMENT_TOO_LARGE"));
    assertThat(p.adjust(120).availableMinutes()).isEqualTo(360);
  }

  @Test
  void extensionOnlyMovesForwardOnAnOpenPackage() {
    var p = pkg(600, 0, 0, TODAY.minusDays(3));
    assertThat(p.extendTo(TODAY.plusDays(30), TODAY).effectiveStatus(TODAY))
        .isEqualTo(PackageStatus.ACTIVE);
    assertThat(p.extendTo(TODAY, TODAY).effectiveStatus(TODAY)).isEqualTo(PackageStatus.ACTIVE);
    // Pas plus tôt, pas déjà passée (après l'expiration mais avant aujourd'hui), pas démesurée.
    for (var wrong : new java.time.LocalDate[] {TODAY.minusDays(3), TODAY.minusDays(1), TODAY.plusDays(1_096)})
      assertThatThrownBy(() -> p.extendTo(wrong, TODAY))
          .isInstanceOfSatisfying(
              PackageRuleException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_EXTENSION"));
    assertThatThrownBy(() -> p.closeAs(PackageStatus.EXPIRED).extendTo(TODAY.plusDays(30), TODAY))
        .isInstanceOf(PackageRuleException.class);
  }

  @Test
  void lessonMovesReplaceTheHoldByTheBilledMinutes() {
    var p = pkg(600, 0, 0, TODAY.plusDays(30)).hold(60);
    assertThat(p.availableMinutes()).isEqualTo(540);
    assertThat(p.settle(60, 45).availableMinutes()).isEqualTo(555);
    assertThat(p.settle(60, 45).consumedMinutes()).isEqualTo(45);
    assertThat(p.release(60).availableMinutes()).isEqualTo(600);
  }

  @Test
  void settlementBeyondTheHoldNeedsMinutesOrANewOverride() {
    var overdrawn = pkg(30, 0, 0, TODAY.plusDays(30)).hold(60);
    assertThat(overdrawn.usableMinutes(TODAY)).isEqualTo(-30);
    assertThat(overdrawn.canSettle(60, 60, false, TODAY)).isTrue();
    assertThat(overdrawn.canSettle(60, 75, false, TODAY)).isFalse();
    assertThat(overdrawn.canSettle(60, 75, true, TODAY)).isTrue();
    var rich = pkg(600, 0, 0, TODAY.plusDays(30)).hold(60);
    assertThat(rich.canSettle(60, 75, false, TODAY)).isTrue();
    assertThat(pkg(600, 0, 0, TODAY.minusDays(1)).usableMinutes(TODAY)).isZero();
  }

  @Test
  void anOverdrawnStudentCanStillBeCredited() {
    var overdrawn = pkg(30, 60, 0, TODAY.plusDays(30));
    assertThat(overdrawn.adjust(60).availableMinutes()).isEqualTo(30);
  }

  @Test
  void cannotCloseAPackageWithHeldLessons() {
    assertThatThrownBy(() -> pkg(600, 60, 0, TODAY).closeAs(PackageStatus.EXPIRED))
        .isInstanceOfSatisfying(
            PackageRuleException.class,
            e -> assertThat(e.getCode()).isEqualTo("PACKAGE_HAS_HOLDS"));
  }
}
