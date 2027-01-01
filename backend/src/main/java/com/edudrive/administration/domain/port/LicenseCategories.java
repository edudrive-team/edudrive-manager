package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.LicenseCategory;
import java.util.List;

public interface LicenseCategories {
  /** Toutes les catégories, triées par code. */
  List<LicenseCategory> all();

  /** Idem, lignes verrouillées jusqu'à la fin de la transaction. */
  List<LicenseCategory> allForUpdate();

  void setActive(String code, boolean active);
}
