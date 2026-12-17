package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.StudentProfile;
import java.util.Optional;
import java.util.UUID;

public interface StudentProfiles {
  boolean isCategoryOffered(String licenseCategory);

  Optional<StudentProfile> find(UUID userId);

  /** Crée le profil, ou change seulement la catégorie visée s'il existe. */
  void save(UUID userId, String licenseCategory);
}
