package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.StudentProfile;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.infrastructure.persistence.entity.StudentProfileEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaStudentProfilesAdapter implements StudentProfiles {
  private final SpringDataStudentProfileRepository repository;

  public JpaStudentProfilesAdapter(SpringDataStudentProfileRepository repository) {
    this.repository = repository;
  }

  @Override
  @Transactional(readOnly = true)
  public boolean isCategoryOffered(String licenseCategory) {
    return repository.isCategoryOffered(licenseCategory);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<StudentProfile> find(UUID userId) {
    return repository
        .findById(userId)
        .map(
            e ->
                new StudentProfile(
                    e.getUserId(),
                    e.getLicenseCategory(),
                    e.getReferentInstructorId(),
                    e.getStatus()));
  }

  @Override
  public void save(UUID userId, String licenseCategory) {
    repository
        .findById(userId)
        .ifPresentOrElse(
            existing -> existing.setLicenseCategory(licenseCategory),
            () -> repository.save(new StudentProfileEntity(userId, licenseCategory)));
  }
}
