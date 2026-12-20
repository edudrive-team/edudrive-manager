package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.ContactChange;
import com.edudrive.users.domain.model.PageResult;
import com.edudrive.users.domain.model.StaffRecord;
import com.edudrive.users.domain.model.StudentRecord;
import com.edudrive.users.domain.model.StudentStatus;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Gestion des comptes par le secrétariat et l'administration (cahier §3.3.1, §3.4.2). */
public interface AccountDirectory {
  record StudentSearch(
      String text,
      StudentStatus status,
      String licenseCategory,
      UUID referentInstructorId,
      int page,
      int size) {}

  PageResult<StudentRecord> searchStudents(StudentSearch search);

  /** role null : tout le personnel (ADMIN, SECRETARY, INSTRUCTOR). */
  PageResult<StaffRecord> searchStaff(UserRole role, String text, int page, int size);

  Optional<StaffRecord> findStaff(UUID id);

  /**
   * Moniteurs au compte actif, triés par nom ; licenseCategory non null : seulement ceux habilités
   * pour cette catégorie.
   */
  List<StaffRecord> activeInstructors(String licenseCategory);

  /** Faux si la version ne correspond plus. Doit être appelé dans une transaction. */
  boolean updateContact(UUID id, long expectedVersion, ContactChange change);

  /** Nouvelle version du compte quand seul le dossier élève change. */
  boolean touch(UUID id, long expectedVersion);

  void changeStatus(UUID id, UserStatus status);

  void replaceCategories(UUID instructorId, Set<String> licenseCategories);
}
