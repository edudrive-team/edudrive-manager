package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.model.LicenseCategory;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.LicenseCategories;
import com.edudrive.security.ApiException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catégories de permis proposées par l'école (cahier §3.4.2). Désactiver une catégorie ferme les
 * nouvelles inscriptions ; les élèves et moniteurs qui l'ont déjà la gardent.
 */
@Service
@Transactional
public class LicenseCategoryService {
  private final LicenseCategories categories;
  private final AuditTrail audit;

  public LicenseCategoryService(LicenseCategories categories, AuditTrail audit) {
    this.categories = categories;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public List<LicenseCategory> offered() {
    return categories.all().stream().filter(LicenseCategory::active).toList();
  }

  @Transactional(readOnly = true)
  public List<LicenseCategory> all() {
    return categories.all();
  }

  public List<LicenseCategory> setActive(UUID admin, String code, boolean active) {
    var before = categories.allForUpdate();
    var target =
        before.stream()
            .filter(c -> c.code().equals(code))
            .findFirst()
            .orElseThrow(
                () -> new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Catégorie introuvable."));
    if (target.active() == active) return before; // déjà fait : pas de trace
    if (!active && before.stream().filter(LicenseCategory::active).count() == 1)
      throw new ApiException(
          ApiException.Kind.CONFLICT, "LAST_LICENSE_CATEGORY",
          "L'école doit proposer au moins une catégorie de permis.");
    categories.setActive(code, active);
    audit.record(
        new AuditEntry(
            admin, "ADMINISTRATION", "LICENSE_CATEGORY_UPDATED", "LICENSE_CATEGORY", code,
            Map.of("active", target.active()), Map.of("active", active)));
    return categories.all();
  }
}
