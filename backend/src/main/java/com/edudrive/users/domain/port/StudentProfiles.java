package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.StudentProfile;
import com.edudrive.users.domain.model.StudentStatus;
import java.util.Optional;
import java.util.UUID;

public interface StudentProfiles {
  boolean isCategoryOffered(String licenseCategory);

  /** B si l'école la propose, sinon la première catégorie proposée. */
  Optional<String> defaultCategory();

  Optional<StudentProfile> find(UUID userId);

  void update(UUID userId, String licenseCategory, StudentStatus status);

  void setReferent(UUID userId, UUID referentInstructorId);

  /** Crée le profil, ou change seulement la catégorie visée s'il existe. */
  void save(UUID userId, String licenseCategory);
}
