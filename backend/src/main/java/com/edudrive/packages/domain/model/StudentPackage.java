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

  /** Même maximum que la validité d'une offre (3 ans). */
  public static final int MAX_EXTENSION_DAYS = 1_095;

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
    // Un ajout est toujours permis, même pour un élève en dépassement sous dérogation.
    if (deltaMinutes < 0 && total < heldMinutes + consumedMinutes)
      throw new PackageRuleException(
          "ADJUSTMENT_TOO_LARGE",
          "Retrait impossible : il ne reste que " + availableMinutes() + " minutes disponibles.");
    return new StudentPackage(
        id, studentId, offerId, status, startsOn, expiresOn, total, heldMinutes, consumedMinutes,
        totalMockExams, usedMockExams, version);
  }

  /**
   * Prolongation : seulement plus tard, pas dans le passé (le forfait resterait expiré), de
   * {@value #MAX_EXTENSION_DAYS} jours au plus, et seulement un forfait non clos.
   */
  public StudentPackage extendTo(LocalDate newExpiry, LocalDate today) {
    if (status != PackageStatus.ACTIVE)
      throw new PackageRuleException("PACKAGE_CLOSED", "Forfait clos : en attribuer un nouveau.");
    if (!newExpiry.isAfter(expiresOn))
      throw new PackageRuleException(
          "INVALID_EXTENSION", "La nouvelle date doit être après le " + expiresOn + ".");
    if (newExpiry.isBefore(today))
      throw new PackageRuleException("INVALID_EXTENSION", "La nouvelle date est déjà passée.");
    LocalDate from = expiresOn.isAfter(today) ? expiresOn : today;
    if (newExpiry.isAfter(from.plusDays(MAX_EXTENSION_DAYS)))
      throw new PackageRuleException(
          "INVALID_EXTENSION", "Prolongation de " + MAX_EXTENSION_DAYS + " jours au maximum.");
    return new StudentPackage(
        id, studentId, offerId, status, startsOn, newExpiry, totalMinutes, heldMinutes,
        consumedMinutes, totalMockExams, usedMockExams, version);
  }

  // --- Mouvements liés aux leçons (contrat PackageLedger de M2) ---

  /**
   * Minutes utilisables : 0 hors des dates de validité ou si le forfait est clos ; négatif pendant
   * un dépassement autorisé, pour que la dette reste visible.
   */
  public int usableMinutes(LocalDate today) {
    boolean inPeriod = !today.isBefore(startsOn) && !today.isAfter(expiresOn);
    return status == PackageStatus.ACTIVE && inPeriod ? availableMinutes() : 0;
  }

  /** Retenue d'une leçon confirmée ; une dérogation autorise un disponible négatif. */
  public StudentPackage hold(int minutes) {
    return withMinutes(heldMinutes + minutes, consumedMinutes);
  }

  /** Libération : la retenue de la leçon est rendue, rien n'est débité. */
  public StudentPackage release(int heldForLesson) {
    return withMinutes(heldMinutes - heldForLesson, consumedMinutes);
  }

  /** Règlement : la retenue de la leçon est remplacée par le débit facturé. */
  public StudentPackage settle(int heldForLesson, int billedMinutes) {
    return withMinutes(heldMinutes - heldForLesson, consumedMinutes + billedMinutes);
  }

  /**
   * Un règlement jusqu'au volume retenu est toujours couvert (y compris une retenue sous
   * dérogation). Au-delà, il faut une nouvelle dérogation ou assez de minutes utilisables.
   */
  public boolean canSettle(int heldForLesson, int billedMinutes, boolean newOverride, LocalDate today) {
    int extra = billedMinutes - heldForLesson;
    return extra <= 0 || newOverride || usableMinutes(today) >= extra;
  }

  private StudentPackage withMinutes(int held, int consumed) {
    return new StudentPackage(
        id, studentId, offerId, status, startsOn, expiresOn, totalMinutes, held, consumed,
        totalMockExams, usedMockExams, version);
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
