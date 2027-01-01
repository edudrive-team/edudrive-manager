package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.domain.model.ContactChange;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.ContactState;
import com.edudrive.users.domain.model.StudentProfile;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.ConfirmedLessons;
import com.edudrive.users.domain.port.ProfilePhotos;
import com.edudrive.users.domain.port.Reauthentication;
import com.edudrive.users.domain.port.Reauthentication.Proof;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Profil de l'utilisateur connecté (cahier §3.1.1). Chacun modifie son nom, son email et son
 * téléphone, les deux derniers après confirmation par code ; l'élève choisit aussi la catégorie visée
 * tant qu'aucune leçon n'a été confirmée.
 */
@Service
public class ProfileService {
  public record MyProfile(
      UserAccount account,
      Optional<StudentProfile> student,
      boolean hasPhoto,
      boolean categoryLocked,
      ContactState contacts,
      boolean hasPassword) {}

  /**
   * email ou phone null : inchangé ; vide : retiré (refusé si c'est le seul contact confirmé).
   * licenseCategory null : inchangée. proof : exigée seulement pour changer ou retirer un contact.
   */
  public record ProfileChange(
      long expectedVersion,
      String firstName,
      String lastName,
      String email,
      String phone,
      String licenseCategory,
      Proof proof) {}

  private final UserAccounts users;
  private final StudentProfiles profiles;
  private final ContactService contacts;
  private final Reauthentication identity;
  private final ConfirmedLessons lessons;
  private final AccountAudit audit;
  private final ProfilePhotos photos;
  private final TransactionTemplate transaction;

  public ProfileService(
      UserAccounts users,
      StudentProfiles profiles,
      ContactService contacts,
      Reauthentication identity,
      ConfirmedLessons lessons,
      AccountAudit audit,
      ProfilePhotos photos,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.profiles = profiles;
    this.contacts = contacts;
    this.identity = identity;
    this.lessons = lessons;
    this.audit = audit;
    this.photos = photos;
    this.transaction = new TransactionTemplate(transactions);
  }

  @Transactional(readOnly = true)
  public MyProfile get(UUID me) {
    var account = users.findById(me).orElseThrow(() -> notFound("Compte"));
    var student = profiles.find(me);
    return new MyProfile(
        account,
        student,
        photos.find(me).isPresent(),
        student.isPresent() && lessons.existFor(me),
        contacts.state(me),
        users.hasPassword(me));
  }

  /** Nom, contacts et catégorie changent ensemble ou pas du tout. */
  public MyProfile update(UUID me, ProfileChange c) {
    // Hors transaction : BCrypt est lent, et un essai refusé doit rester compté.
    boolean proven = proveIdentityIfNeeded(me, c);
    saving(
        transaction,
        () -> {
          var before = get(me);
          var account = before.account();
          var wanted = wanted(account, c);
          // Modifié entre-temps (demande annulée sur un autre appareil) : la preuve devient nécessaire.
          if (!proven && contacts.changes(account, wanted)) throw stale();
          var contact = contacts.apply(me, account, c.expectedVersion(), wanted);
          var diff =
              new Diff()
                  .field("firstName", account.firstName(), contact.firstName())
                  .field("lastName", account.lastName(), contact.lastName())
                  .field("email", account.email(), contact.email())
                  .field("phone", account.phone(), contact.phone());
          if (c.licenseCategory() != null) changeCategory(me, before, c.licenseCategory(), diff);
          if (!diff.isEmpty()) audit.record(me, "PROFILE_UPDATED", me, diff);
          return null;
        });
    return get(me);
  }

  private boolean proveIdentityIfNeeded(UUID me, ProfileChange c) {
    var account = users.findById(me).orElseThrow(() -> notFound("Compte"));
    if (!contacts.changes(account, wanted(account, c))) return false;
    // Formulaire périmé : inutile de compter un essai pour une modification qui sera refusée.
    if (account.version() != c.expectedVersion()) throw stale();
    identity.require(account, c.proof());
    return true;
  }

  private static ContactChange wanted(UserAccount account, ProfileChange c) {
    return contact(
        c.firstName(),
        c.lastName(),
        c.email() == null ? account.email() : c.email(),
        c.phone() == null ? account.phone() : c.phone(),
        account);
  }

  public void sendContactCode(UUID me, Type type) {
    contacts.sendCode(me, me, type);
  }

  public MyProfile confirmContact(UUID me, Type type, String code) {
    contacts.confirm(me, me, type, code);
    return get(me);
  }

  public MyProfile cancelContactChange(UUID me, Type type) {
    contacts.cancelChange(me, me, type);
    return get(me);
  }

  private void changeCategory(UUID me, MyProfile before, String wanted, Diff diff) {
    var student =
        before
            .student()
            .orElseThrow(
                () -> invalid("NOT_A_STUDENT", "Seul un élève vise une catégorie de permis."));
    if (wanted.equals(student.licenseCategory())) return;
    if (!profiles.isCategoryOffered(wanted))
      throw invalid("UNKNOWN_CATEGORY", "Catégorie de permis non proposée.");
    if (before.categoryLocked())
      throw new ApiException(
          ApiException.Kind.CONFLICT,
          "LICENSE_CATEGORY_LOCKED",
          "Une leçon a déjà été confirmée : adressez-vous au secrétariat pour changer de catégorie.");
    profiles.save(me, wanted);
    diff.field("licenseCategory", student.licenseCategory(), wanted);
  }
}
