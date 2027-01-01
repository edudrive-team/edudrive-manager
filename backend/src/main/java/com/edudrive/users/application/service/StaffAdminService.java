package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.domain.model.*;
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
      String initialPassword,
      Set<String> categories) {}

  private final UserAccounts users;
  private final StudentProfiles categories;
  private final AccountDirectory directory;
  private final StudentAccountService passwords;
  private final AccountAudit audit;
  private final AdminAccountGuard adminAccounts;
  private final TransactionTemplate transaction;

  public StaffAdminService(
      UserAccounts users,
      StudentProfiles categories,
      AccountDirectory directory,
      StudentAccountService passwords,
      AccountAudit audit,
      AdminAccountGuard adminAccounts,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.categories = categories;
    this.directory = directory;
    this.passwords = passwords;
    this.audit = audit;
    this.adminAccounts = adminAccounts;
    this.transaction = new TransactionTemplate(transactions);
  }

  public StaffRecord create(UUID actor, NewStaff s) {
    if (s.role() == null || s.role() == UserRole.STUDENT)
      throw invalid("INVALID_ROLE", "Rôle attendu : INSTRUCTOR, SECRETARY ou ADMIN.");
    adminAccounts.check(actor, s.role());
    var contact = contact(s.firstName(), s.lastName(), s.email(), s.phone());
    var taught = checkedCategories(s.role(), s.categories(), Set.of());
    String hash = passwords.checkAndHash(s.initialPassword());
    UUID id =
        saving(
            transaction,
            () -> {
              var account =
                  new UserAccount(
                      UUID.randomUUID(),
                      contact.email(),
                      contact.phone(),
                      hash,
                      contact.firstName(),
                      contact.lastName(),
                      s.role(),
                      UserStatus.ACTIVE,
                      LoginGuard.CLEAR,
                      0);
              users.create(account);
              directory.replaceCategories(account.id(), taught);
              audit.record(
                  actor,
                  "STAFF_CREATED",
                  account.id(),
                  new Diff().field("role", null, s.role()).field("categories", null, taught));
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
          var contact = contact(firstName, lastName, email, phone, before);
          if (!directory.updateContact(id, expectedVersion, contact)) throw stale();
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
