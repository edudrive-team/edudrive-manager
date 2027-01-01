package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.domain.model.*;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Moniteurs, secrétaires et administrateurs (cahier §3.4.2). */
@Service
public class StaffAdminService {
  public record NewStaff(
      UserRole role,
      String email,
      String phone,
      String firstName,
      String lastName,
      Set<String> categories) {}

  private final UserAccounts users;
  private final StudentProfiles categories;
  private final AccountDirectory directory;
  private final StudentAccountService passwords;
  private final ContactService contacts;
  private final AccountAudit audit;
  private final AdminAccountGuard adminAccounts;
  private final TransactionTemplate transaction;

  public StaffAdminService(
      UserAccounts users,
      StudentProfiles categories,
      AccountDirectory directory,
      StudentAccountService passwords,
      ContactService contacts,
      AccountAudit audit,
      AdminAccountGuard adminAccounts,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.categories = categories;
    this.directory = directory;
    this.passwords = passwords;
    this.contacts = contacts;
    this.audit = audit;
    this.adminAccounts = adminAccounts;
    this.transaction = new TransactionTemplate(transactions);
  }

  /** Compte PENDING, activé par le lien d'invitation comme celui d'un élève inscrit au guichet. */
  public StaffRecord create(UUID actor, NewStaff s) {
    if (s.role() == null || s.role() == UserRole.STUDENT)
      throw invalid("INVALID_ROLE", "Rôle attendu : INSTRUCTOR, SECRETARY ou ADMIN.");
    adminAccounts.check(actor, s.role());
    var contact = contact(s.firstName(), s.lastName(), s.email(), s.phone());
    var taught = checkedCategories(s.role(), s.categories(), Set.of());
    var invited = contacts.forInvitation(contact);
    String hash = passwords.unknownPasswordHash();
    UUID id =
        saving(
            transaction,
            () -> {
              var account =
                  new UserAccount(
                      UUID.randomUUID(),
                      invited.email(),
                      invited.phone(),
                      hash,
                      contact.firstName(),
                      contact.lastName(),
                      s.role(),
                      UserStatus.PENDING,
                      LoginGuard.CLEAR,
                      0);
              users.create(account);
              directory.replaceCategories(account.id(), taught);
              audit.record(
                  actor,
                  "STAFF_CREATED",
                  account.id(),
                  new Diff().field("role", null, s.role()).field("categories", null, taught));
              contacts.welcome(actor, account, contact);
              return account.id();
            });
    return get(id);
  }

  public PageResult<StaffRecord> search(UserRole role, String text, int page, int size) {
    return directory.searchStaff(role, text, page, size);
  }

  public StaffRecord get(UUID id) {
    return directory.findStaff(id).orElseThrow(() -> notFound("Membre du personnel"));
  }

  public StaffRecord update(
      UUID actor, UUID id, long expectedVersion, String firstName, String lastName, String email,
      String phone) {
    saving(
        transaction,
        () -> {
          var before = get(id).account();
          adminAccounts.check(actor, before.role());
          var wanted = contact(firstName, lastName, email, phone, before);
          // Sinon un administrateur contournerait le mot de passe exigé par son propre profil.
          if (actor.equals(id) && contacts.changes(before, wanted))
            throw new ApiException(
                ApiException.Kind.CONFLICT,
                "OWN_CONTACT_IN_PROFILE",
                "Modifier son propre email ou téléphone depuis son profil.");
          var contact = contacts.apply(actor, before, expectedVersion, wanted);
          var diff =
              new Diff()
                  .field("firstName", before.firstName(), contact.firstName())
                  .field("lastName", before.lastName(), contact.lastName())
                  .field("email", before.email(), contact.email())
                  .field("phone", before.phone(), contact.phone());
          if (!diff.isEmpty()) audit.record(actor, "STAFF_UPDATED", id, diff);
          return null;
        });
    return get(id);
  }

  public StaffRecord resendInvitation(UUID actor, UUID id) {
    checkManaged(actor, id);
    contacts.resendInvitation(actor, id);
    return get(id);
  }

  public void sendContactCode(UUID actor, UUID id, Type type) {
    checkManaged(actor, id);
    contacts.sendCode(actor, id, type);
  }

  public StaffRecord confirmContact(UUID actor, UUID id, Type type, String code) {
    checkManaged(actor, id);
    contacts.confirm(actor, id, type, code);
    return get(id);
  }

  public StaffRecord cancelContactChange(UUID actor, UUID id, Type type) {
    checkManaged(actor, id);
    contacts.cancelChange(actor, id, type);
    return get(id);
  }

  private void checkManaged(UUID actor, UUID id) {
    adminAccounts.check(actor, get(id).account().role());
  }

  /** Catégories enseignées, qui conditionnent les leçons et le rôle de référent. */
  public StaffRecord setCategories(UUID actor, UUID id, long expectedVersion, Set<String> wanted) {
    transaction.executeWithoutResult(
        t -> {
          var before = get(id);
          var taught = checkedCategories(before.account().role(), wanted, before.categories());
          if (before.account().role() != UserRole.INSTRUCTOR)
            throw invalid("NOT_AN_INSTRUCTOR", "Seul un moniteur enseigne des catégories.");
          if (!directory.touch(id, expectedVersion)) throw stale();
          directory.replaceCategories(id, taught);
          audit.record(
              actor, "CATEGORIES_CHANGED", id, new Diff().field("categories", before.categories(), taught));
        });
    return get(id);
  }

  /** kept : déjà enseignées ; une catégorie que l'école ne propose plus peut être gardée. */
  private TreeSet<String> checkedCategories(UserRole role, Set<String> wanted, Set<String> kept) {
    var taught = new TreeSet<String>(wanted == null ? Set.of() : wanted);
    if (role != UserRole.INSTRUCTOR && !taught.isEmpty())
      throw invalid("NOT_AN_INSTRUCTOR", "Seul un moniteur enseigne des catégories.");
    for (String category : taught)
      if (!kept.contains(category) && !categories.isCategoryOffered(category))
        throw invalid("UNKNOWN_CATEGORY", "Catégorie de permis non proposée : " + category + ".");
    return taught;
  }
}
