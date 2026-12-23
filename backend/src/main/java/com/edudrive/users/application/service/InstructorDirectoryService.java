package com.edudrive.users.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.domain.model.StaffRecord;
import com.edudrive.users.domain.model.StudentStatus;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.domain.port.StudentProfiles;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moniteurs proposés à la réservation (cahier §3.1.2). Un élève en formation ne voit que les
 * moniteurs habilités pour sa catégorie ; le personnel peut filtrer par catégorie.
 */
@Service
@Transactional(readOnly = true)
public class InstructorDirectoryService {
  private final AccountDirectory directory;
  private final StudentProfiles profiles;

  public InstructorDirectoryService(AccountDirectory directory, StudentProfiles profiles) {
    this.directory = directory;
    this.profiles = profiles;
  }

  /** licenseCategory : filtre du personnel ; ignoré pour un élève (sa propre catégorie). */
  public List<StaffRecord> list(AuthenticatedUser me, String licenseCategory) {
    if (me.role() != UserRole.STUDENT) return directory.activeInstructors(blankToNull(licenseCategory));
    var profile =
        profiles
            .find(me.id())
            .filter(p -> p.status() == StudentStatus.ACTIVE)
            .orElseThrow(
                () ->
                    new ApiException(
                        ApiException.Kind.FORBIDDEN,
                        "STUDENT_NOT_ACTIVE",
                        "Réservé aux élèves en formation."));
    return directory.activeInstructors(profile.licenseCategory());
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
