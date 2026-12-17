package com.edudrive.packages.domain.model;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Forfait attribué à un élève. Les quantités sont copiées depuis l'offre au moment de l'attribution.
 * Disponible = total - retenu (leçons à venir) - consommé (leçons passées).
 */
public record StudentPackage(
    UUID id,
    UUID studentId,
    UUID offerId,
    PackageStatus status,
    LocalDate startsOn,
    LocalDate expiresOn,
    int totalMinutes,
    int heldMinutes,
    int consumedMinutes,
    int totalMockExams,
    int usedMockExams,
    long version) {

  public int availableMinutes() {
    return totalMinutes - heldMinutes - consumedMinutes;
  }

  /** Un forfait ACTIVE dont la date est passée ou le solde vide n'est plus utilisable. */
  public PackageStatus effectiveStatus(LocalDate today) {
    if (status != PackageStatus.ACTIVE) return status;
    if (today.isAfter(expiresOn)) return PackageStatus.EXPIRED;
    if (availableMinutes() <= 0) return PackageStatus.EXHAUSTED;
    return PackageStatus.ACTIVE;
  }

  public boolean isUsable(LocalDate today) {
    return effectiveStatus(today) == PackageStatus.ACTIVE && !today.isBefore(startsOn);
  }

  public Set<PackageAlert> alerts(LocalDate today, AlertThresholds thresholds) {
    var alerts = EnumSet.noneOf(PackageAlert.class);
    switch (effectiveStatus(today)) {
      case EXPIRED -> alerts.add(PackageAlert.EXPIRED);
      case EXHAUSTED -> alerts.add(PackageAlert.EXHAUSTED);
      case ACTIVE -> {
        if (availableMinutes() <= thresholds.lowBalanceMinutes())
          alerts.add(PackageAlert.LOW_BALANCE);
        if (!expiresOn.isAfter(today.plusDays(thresholds.expiringWithinDays())))
          alerts.add(PackageAlert.EXPIRING_SOON);
      }
      default -> {}
    }
    return alerts;
  }

  /**
   * Ajout ou retrait d'heures. Un retrait ne peut pas descendre sous ce qui est déjà retenu ou
   * consommé : on ne retire pas des heures déjà faites.
   */
  public StudentPackage adjust(int deltaMinutes) {
    if (deltaMinutes == 0) throw new PackageRuleException("ZERO_ADJUSTMENT", "Ajustement nul.");
    int total = totalMinutes + deltaMinutes;
    if (total < heldMinutes + consumedMinutes)
      throw new PackageRuleException(
          "ADJUSTMENT_TOO_LARGE",
          "Retrait impossible : il ne reste que " + availableMinutes() + " minutes disponibles.");
    return new StudentPackage(
        id, studentId, offerId, status, startsOn, expiresOn, total, heldMinutes, consumedMinutes,
        totalMockExams, usedMockExams, version);
  }

  /** Prolongation : seulement plus tard, et seulement un forfait non clos. */
  public StudentPackage extendTo(LocalDate newExpiry) {
    if (status != PackageStatus.ACTIVE)
      throw new PackageRuleException("PACKAGE_CLOSED", "Forfait clos : en attribuer un nouveau.");
    if (!newExpiry.isAfter(expiresOn))
      throw new PackageRuleException(
          "INVALID_EXTENSION", "La nouvelle date doit être après le " + expiresOn + ".");
    return new StudentPackage(
        id, studentId, offerId, status, startsOn, newExpiry, totalMinutes, heldMinutes,
        consumedMinutes, totalMockExams, usedMockExams, version);
  }

  /** Clôture d'un forfait expiré ou épuisé, pour en attribuer un nouveau. */
  public StudentPackage closeAs(PackageStatus closed) {
    if (heldMinutes > 0)
      throw new PackageRuleException(
          "PACKAGE_HAS_HOLDS",
          "Des leçons à venir sont encore réservées sur ce forfait : les régler ou les annuler.");
    return new StudentPackage(
        id, studentId, offerId, closed, startsOn, expiresOn, totalMinutes, heldMinutes,
        consumedMinutes, totalMockExams, usedMockExams, version);
  }
}
