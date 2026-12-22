package com.edudrive.packages.domain.port;

import com.edudrive.packages.domain.model.PackageAlert;
import com.edudrive.packages.domain.model.StudentPackage;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentPackages {
  /** Forfait au statut ACTIVE en base (au plus un), éventuellement expiré ou épuisé en pratique. */
  Optional<StudentPackage> findActive(UUID studentId);

  /** Verrouille la ligne jusqu'à la fin de la transaction. */
  Optional<StudentPackage> findActiveForUpdate(UUID studentId);

  Optional<StudentPackage> findForUpdate(UUID packageId);

  List<StudentPackage> history(UUID studentId);

  void create(StudentPackage studentPackage);

  /** Écrit statut, dates et quantités ; contrôle la version lue. */
  void update(StudentPackage studentPackage);

  /** Vue d'ensemble pour le secrétariat ; alert null : tous les forfaits ACTIVE. */
  record Overview(
      UUID studentId, String firstName, String lastName, String offerName, StudentPackage pkg) {}

  List<Overview> overview(
      PackageAlert alert, LocalDate today, int lowBalanceMinutes, int expiringWithinDays,
      int page, int size);

  long countOverview(
      PackageAlert alert, LocalDate today, int lowBalanceMinutes, int expiringWithinDays);
}
