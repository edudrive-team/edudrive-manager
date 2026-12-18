package com.edudrive.packages.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Retenue d'une leçon (table package_holds) : une seule par leçon, et une seule clôture, libération
 * OU règlement. La dérogation de solde accordée à la retenue est conservée ici.
 */
public record PackageHold(
    UUID lessonId,
    UUID studentPackageId,
    int heldMinutes,
    boolean overdraftAuthorized,
    Status status,
    Integer settledMinutes,
    Instant createdAt,
    Instant closedAt) {

  public enum Status {
    HELD,
    RELEASED,
    SETTLED
  }

  public static PackageHold open(
      UUID lessonId, UUID packageId, int minutes, boolean overdraft, Instant now) {
    return new PackageHold(lessonId, packageId, minutes, overdraft, Status.HELD, null, now, null);
  }

  public PackageHold release(Instant now) {
    requireOpen();
    return new PackageHold(
        lessonId, studentPackageId, heldMinutes, overdraftAuthorized, Status.RELEASED, null,
        createdAt, now);
  }

  public PackageHold settle(int billedMinutes, Instant now) {
    requireOpen();
    return new PackageHold(
        lessonId, studentPackageId, heldMinutes, overdraftAuthorized, Status.SETTLED,
        billedMinutes, createdAt, now);
  }

  private void requireOpen() {
    if (status != Status.HELD)
      throw new PackageRuleException(
          "LESSON_ALREADY_CLOSED", "Cette leçon a déjà été libérée ou réglée.");
  }
}
