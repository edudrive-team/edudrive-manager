package com.edudrive.users.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.PasswordPolicy;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Création des comptes élèves, commune à l'inscription en ligne et au guichet. */
@Service
public class StudentAccountService {
  /** email ou phone peut être null, pas les deux ; passwordHash est déjà haché. */
  public record NewStudent(
      String email,
      String phone,
      String passwordHash,
      String firstName,
      String lastName,
      String licenseCategory) {}

  private final UserAccounts users;
  private final StudentProfiles profiles;
  private final PasswordEncoder passwords;

  public StudentAccountService(
      UserAccounts users, StudentProfiles profiles, PasswordEncoder passwords) {
    this.users = users;
    this.profiles = profiles;
    this.passwords = passwords;
  }

  /** À appeler hors transaction : le calcul BCrypt est volontairement lent. */
  public String checkAndHash(String password) {
    var missing = PasswordPolicy.violations(password);
    if (!missing.isEmpty())
      throw new ApiException(
          ApiException.Kind.INVALID,
          "WEAK_PASSWORD",
          "Mot de passe trop faible. Il manque : " + String.join(", ", missing) + ".");
    return passwords.encode(password);
  }

  /** Compte créé par l'école : personne ne connaît ce mot de passe, l'invitation en fait choisir un. */
  public String unknownPasswordHash() {
    return passwords.encode(UUID.randomUUID().toString());
  }

  /** Refus INVALID_NAME sur le champ concerné. */
  public void requireNames(String firstName, String lastName) {
    AccountRules.name(firstName, "firstName");
    AccountRules.name(lastName, "lastName");
  }

  public void requireCategory(String licenseCategory) {
    if (!profiles.isCategoryOffered(licenseCategory))
      throw new ApiException(
          ApiException.Kind.INVALID, "UNKNOWN_CATEGORY", "Catégorie de permis non proposée.");
  }

  /**
   * Catégorie provisoire d'un élève inscrit sans en choisir une (fournisseur d'identité) : le profil
   * en exige une, que l'élève change tant qu'aucune leçon n'est confirmée.
   */
  public String defaultCategory() {
    return profiles
        .defaultCategory()
        .orElseThrow(
            () ->
                new ApiException(
                    ApiException.Kind.INVALID,
                    "UNKNOWN_CATEGORY",
                    "Aucune catégorie de permis proposée."));
  }

  /**
   * @param status PENDING tant que le contact n'est pas confirmé, ACTIVE s'il l'est déjà (fournisseur
   *     d'identité)
   */
  @Transactional
  public UserAccount create(NewStudent student, UserStatus status) {
    if (status != UserStatus.PENDING && status != UserStatus.ACTIVE)
      throw new IllegalArgumentException("Statut initial impossible : " + status);
    var account =
        new UserAccount(
            UUID.randomUUID(),
            student.email(),
            student.phone(),
            student.passwordHash(),
            AccountRules.name(student.firstName(), "firstName"),
            AccountRules.name(student.lastName(), "lastName"),
            UserRole.STUDENT,
            status,
            LoginGuard.CLEAR,
            0);
    users.create(account);
    profiles.save(account.id(), student.licenseCategory());
    return account;
  }

  /** Une nouvelle inscription remplace celle qui n'a jamais été activée. */
  @Transactional
  public void replacePending(UUID id, NewStudent student) {
    users.updatePending(
        id,
        student.passwordHash(),
        AccountRules.name(student.firstName(), "firstName"),
        AccountRules.name(student.lastName(), "lastName"));
    profiles.save(id, student.licenseCategory());
  }
}
