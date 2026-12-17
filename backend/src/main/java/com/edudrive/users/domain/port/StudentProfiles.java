package com.edudrive.users.domain.port;

import java.util.UUID;

public interface StudentProfiles {
  boolean isCategoryOffered(String licenseCategory);

  /** Crée le profil ou change la catégorie visée. */
  void save(UUID userId, String licenseCategory);
}
