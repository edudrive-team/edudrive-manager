package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.application.service.StudentAccountService.NewStudent;
import com.edudrive.users.domain.model.*;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.domain.port.AccountDirectory.StudentSearch;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Inscription au guichet et dossiers élèves (cahier §3.3.1). */
@Service
public class StudentAdminService {
  public record DeskStudent(
      String email,
      String phone,
      String firstName,
      String lastName,
      String licenseCategory,
      UUID referentInstructorId) {}

  public record StudentChange(
      long expectedVersion,
      String email,
      String phone,
      String firstName,
      String lastName,
      String licenseCategory,
      StudentStatus studentStatus) {}

  private final UserAccounts users;
  private final StudentProfiles profiles;
  private final AccountDirectory directory;
  private final StudentAccountService students;
  private final ContactService contacts;
  private final AccountAudit audit;
  private final TransactionTemplate transaction;

  public StudentAdminService(
      UserAccounts users,
      StudentProfiles profiles,
      AccountDirectory directory,
      StudentAccountService students,
      ContactService contacts,
      AccountAudit audit,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.profiles = profiles;
    this.directory = directory;
    this.students = students;
    this.contacts = contacts;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * Compte PENDING : l'élève reçoit un lien pour choisir son mot de passe, ce qui confirme son contact
   * et active le compte. Le secrétariat ne connaît jamais ce mot de passe.
   */
  public StudentRecord create(UUID actor, DeskStudent d) {
    var contact = contact(d.firstName(), d.lastName(), d.email(), d.phone());
    students.requireCategory(d.licenseCategory());
    var invited = contacts.forInvitation(contact);
    String hash = students.unknownPasswordHash();
    UUID id =
        saving(
            transaction,
            () -> {
              var account =
                  students.create(
                      new NewStudent(
                          invited.email(),
                          invited.phone(),
                          hash,
                          contact.firstName(),
                          contact.lastName(),
                          d.licenseCategory()),
                      UserStatus.PENDING);
              if (d.referentInstructorId() != null)
                assignReferent(account.id(), d.licenseCategory(), d.referentInstructorId());
              audit.record(
                  actor,
                  "STUDENT_CREATED",
                  account.id(),
                  new Diff()
                      .field("licenseCategory", null, d.licenseCategory())
                      .field("referentInstructorId", null, d.referentInstructorId()));
              contacts.welcome(actor, account, contact);
              return account.id();
            });
    return get(id);
  }

  public PageResult<StudentRecord> search(StudentSearch search) {
    return directory.searchStudents(search);
  }

  public StudentRecord get(UUID id) {
    var account =
        users
            .findById(id)
            .filter(u -> u.role() == UserRole.STUDENT)
            .orElseThrow(() -> notFound("Élève"));
    return new StudentRecord(
        account, profiles.find(id).orElseThrow(() -> notFound("Dossier")), contacts.state(id));
  }

  public StudentRecord update(UUID actor, UUID id, StudentChange c) {
    saving(
        transaction,
        () -> {
          var before = get(id);
          var wanted =
              contact(c.firstName(), c.lastName(), c.email(), c.phone(), before.account());
          // Une catégorie que l'école ne propose plus reste acquise aux élèves déjà inscrits.
          if (!c.licenseCategory().equals(before.profile().licenseCategory()))
            students.requireCategory(c.licenseCategory());
          var contact = contacts.apply(actor, before.account(), c.expectedVersion(), wanted);
          profiles.update(id, c.licenseCategory(), c.studentStatus());
          var diff =
              new Diff()
                  .field("firstName", before.account().firstName(), contact.firstName())
                  .field("lastName", before.account().lastName(), contact.lastName())
                  .field("email", before.account().email(), contact.email())
                  .field("phone", before.account().phone(), contact.phone())
                  .field(
                      "licenseCategory", before.profile().licenseCategory(), c.licenseCategory())
                  .field("studentStatus", before.profile().status(), c.studentStatus());
          if (!diff.isEmpty()) audit.record(actor, "STUDENT_UPDATED", id, diff);
          return null;
        });
    return get(id);
  }

  public StudentRecord resendInvitation(UUID actor, UUID id) {
    get(id); // 404 si ce n'est pas un élève
    contacts.resendInvitation(actor, id);
    return get(id);
  }

  /** Nouveau code au contact en attente : l'élève le donne au secrétariat, ou le saisit lui-même. */
  public void sendContactCode(UUID actor, UUID id, Type type) {
    get(id);
    contacts.sendCode(actor, id, type);
  }

  public StudentRecord confirmContact(UUID actor, UUID id, Type type, String code) {
    get(id);
    contacts.confirm(actor, id, type, code);
    return get(id);
  }

  public StudentRecord cancelContactChange(UUID actor, UUID id, Type type) {
    get(id);
    contacts.cancelChange(actor, id, type);
    return get(id);
  }

  /** Moniteur référent (§3.3.1) ; null le retire. */
  public StudentRecord setReferent(UUID actor, UUID id, UUID instructorId) {
    transaction.executeWithoutResult(
        t -> {
          var before = get(id);
          if (!directory.touch(id, before.account().version())) throw stale();
          if (instructorId == null) profiles.setReferent(id, null);
          else assignReferent(id, before.profile().licenseCategory(), instructorId);
          audit.record(
              actor,
              "REFERENT_CHANGED",
              id,
              new Diff()
                  .field(
                      "referentInstructorId", before.profile().referentInstructorId(), instructorId));
        });
    return get(id);
  }

  private void assignReferent(UUID student, String category, UUID instructorId) {
    boolean qualified =
        users
                .findById(instructorId)
                .filter(u -> u.role() == UserRole.INSTRUCTOR && u.status() == UserStatus.ACTIVE)
                .isPresent()
            && users.teaches(instructorId, category);
    if (!qualified)
      throw new ApiException(
          ApiException.Kind.INVALID,
          "INVALID_REFERENT",
          "Le référent doit être un moniteur actif habilité pour la catégorie " + category + ".");
    profiles.setReferent(student, instructorId);
  }
}
