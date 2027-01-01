package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.application.service.StudentAccountService.NewStudent;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Inscription en ligne d'un élève puis activation par code. */
@Service
public class RegistrationService {
  public record Registration(
      String identifier,
      String password,
      String firstName,
      String lastName,
      String licenseCategory) {}

  private final UserAccounts users;
  private final StudentAccountService students;
  private final OneTimeCodeService codes;
  private final CodeDelivery delivery;
  private final PasswordVerifier passwords;
  private final AuthService auth;
  private final LoginAttemptService attempts;
  private final AuthAudit audit;
  private final TransactionTemplate transaction;

  public RegistrationService(
      UserAccounts users,
      StudentAccountService students,
      OneTimeCodeService codes,
      CodeDelivery delivery,
      PasswordVerifier passwords,
      AuthService auth,
      LoginAttemptService attempts,
      AuthAudit audit,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.students = students;
    this.codes = codes;
    this.delivery = delivery;
    this.passwords = passwords;
    this.auth = auth;
    this.attempts = attempts;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /** Ne dit pas si le contact a déjà un compte : l'appelant reçoit toujours la même réponse. */
  public void register(Registration r) {
    delivery.requireAvailable();
    ContactIdentifier contact =
        ContactIdentifier.parse(r.identifier())
            .orElseThrow(
                () ->
                    new ApiException(
                        ApiException.Kind.INVALID,
                        "INVALID_IDENTIFIER",
                        "Email ou numéro de téléphone marocain invalide.",
                        "identifier"));
    // Avant de chercher le compte : la réponse ne doit pas dépendre de son existence.
    students.requireNames(r.firstName(), r.lastName());
    students.requireCategory(r.licenseCategory());
    var student =
        new NewStudent(
            contact.email(),
            contact.phone(),
            students.checkAndHash(r.password()),
            r.firstName(),
            r.lastName(),
            r.licenseCategory());
    try {
      transaction.executeWithoutResult(t -> save(contact, student));
    } catch (DataIntegrityViolationException alreadyTaken) {
      // Deux inscriptions simultanées du même contact : la première l'emporte, son code est parti.
      if (users.findByIdentifier(contact.value()).isEmpty()) throw alreadyTaken;
    }
  }

  private void save(ContactIdentifier contact, NewStudent student) {
    var existing = users.findByIdentifier(contact.value());
    if (existing.isEmpty()) {
      UserAccount created = students.create(student, UserStatus.PENDING);
      codes.issue(created, CodePurpose.ACTIVATION);
      audit.registered(created.id());
      return;
    }
    var pending = lockPending(existing);
    if (reinvited(pending)) return; // dossier déjà ouvert par l'école : il n'est pas réécrit
    pending
        .filter(u -> codes.canIssue(u.id(), CodePurpose.ACTIVATION))
        .ifPresent(
            user -> {
              students.replacePending(user.id(), student);
              codes.issue(user, CodePurpose.ACTIVATION);
              audit.registered(user.id());
            });
  }

  /** Nouveau code d'activation ; sans effet visible si le compte n'existe pas ou est déjà actif. */
  public void resendCode(String identifier) {
    delivery.requireAvailable();
    transaction.executeWithoutResult(
        t -> {
          var pending = lockPending(users.findByIdentifier(identifier));
          if (reinvited(pending)) return;
          pending
              .filter(u -> codes.canIssue(u.id(), CodePurpose.ACTIVATION))
              .ifPresent(user -> codes.issue(user, CodePurpose.ACTIVATION));
        });
  }

  private Optional<UserAccount> lockPending(Optional<UserAccount> found) {
    return found
        .flatMap(u -> users.findForUpdate(u.id()))
        .filter(u -> u.status() == UserStatus.PENDING);
  }

  /**
   * Compte créé par l'école, élève ou personnel : seule son invitation l'active. Une inscription en
   * ligne avec le même contact la renvoie, sans toucher au compte.
   */
  private boolean reinvited(Optional<UserAccount> pending) {
    var invited =
        pending.filter(u -> u.role() != UserRole.STUDENT || users.invited(u.id()));
    invited
        .filter(u -> codes.canIssue(u.id(), CodePurpose.INVITATION))
        .ifPresent(
            u -> {
              codes.issue(u, CodePurpose.INVITATION);
              audit.invitationResent(u.id());
            });
    return invited.isPresent();
  }

  /**
   * Le mot de passe est exigé avec le code. Sinon, quelqu'un pourrait préinscrire l'email d'une
   * victime avec son propre mot de passe et attendre qu'elle saisisse le code reçu.
   */
  public AuthService.Session activate(String identifier, String code, String password) {
    var found = users.findByIdentifier(identifier);
    boolean passwordValid = passwords.matches(password, found);
    Optional<UserAccount> activated =
        transaction.execute(t -> found.flatMap(u -> activate(u, code, passwordValid)));
    return auth.open(
        activated.orElseThrow(
            () ->
                new ApiException(
                    ApiException.Kind.INVALID,
                    "INVALID_CODE",
                    "Code ou mot de passe incorrect, ou code expiré. Demander un nouveau code si"
                        + " besoin.")));
  }

  private Optional<UserAccount> activate(UserAccount checked, String code, boolean passwordValid) {
    UserAccount user = users.findForUpdate(checked.id()).orElse(null);
    if (user == null || user.status() != UserStatus.PENDING) return Optional.empty();
    // L'inscription a pu être remplacée pendant le calcul BCrypt.
    boolean samePassword = user.passwordHash().equals(checked.passwordHash());
    if (!codes.consume(user.id(), CodePurpose.ACTIVATION, code, passwordValid && samePassword)) {
      audit.activationFailed(user.id());
      return Optional.empty();
    }
    users.activate(user.id());
    audit.activated(user.id());
    return Optional.of(user);
  }

  public enum LinkOutcome {
    ACTIVATED,
    WRONG_PASSWORD,
    /** Trop d'échecs : même blocage temporaire que la connexion. */
    LOCKED,
    INVALID_LINK
  }

  /** Vrai si le lien de l'email peut encore servir. Ne change rien. */
  public boolean linkUsable(String token) {
    return pendingByLink(token).isPresent();
  }

  /**
   * Activation par le lien de l'email. Le mot de passe est exigé pour la même raison qu'avec le code :
   * le titulaire de la boîte n'est pas forcément celui qui a rempli l'inscription. Aucune session n'est
   * ouverte, l'élève se connecte ensuite.
   */
  public LinkOutcome activateByLink(String token, String password) {
    var found = pendingByLink(token);
    if (found.isEmpty()) return LinkOutcome.INVALID_LINK;
    // BCrypt hors transaction. Si l'inscription est remplacée entre-temps, son lien l'est aussi : le
    // contrôle sous verrou le refuse.
    boolean valid =
        password != null && password.length() <= 200 && passwords.matches(password, found);
    return transaction.execute(
        t -> {
          var user = lockedByLink(token);
          if (user.isEmpty()) return LinkOutcome.INVALID_LINK;
          UUID id = user.get().id();
          if (attempts.locked(user.get())) return LinkOutcome.LOCKED;
          if (!valid) {
            audit.activationFailed(id);
            return attempts.failed(id) ? LinkOutcome.LOCKED : LinkOutcome.WRONG_PASSWORD;
          }
          codes.close(id, CodePurpose.ACTIVATION);
          attempts.succeeded(id);
          users.activate(id);
          audit.activated(id);
          return LinkOutcome.ACTIVATED;
        });
  }

  /**
   * « Je n'ai pas créé ce compte » : l'inscription en attente disparaît avec son code et son lien. Sans
   * mot de passe, puisque le titulaire de la boîte ne le connaît pas.
   */
  public boolean cancelByLink(String token) {
    return Boolean.TRUE.equals(
        transaction.execute(
            t -> {
              var user = lockedByLink(token);
              user.ifPresent(
                  u -> {
                    users.deletePending(u.id());
                    audit.registrationCancelled(u.id());
                  });
              return user.isPresent();
            }));
  }

  private Optional<UserAccount> pendingByLink(String token) {
    return transaction.execute(
        t ->
            linkOwner(token)
                .flatMap(users::findById)
                .filter(u -> isPendingWithLink(u, token)));
  }

  private Optional<UserAccount> lockedByLink(String token) {
    return linkOwner(token)
        .flatMap(users::findForUpdate)
        .filter(u -> isPendingWithLink(u, token));
  }

  private boolean isPendingWithLink(UserAccount user, String token) {
    return user.status() == UserStatus.PENDING
        && codes.linkUsable(user.id(), CodePurpose.ACTIVATION, token);
  }

  private Optional<UUID> linkOwner(String token) {
    return token == null || token.isBlank() || token.length() > 100
        ? Optional.empty()
        : codes.linkOwner(token);
  }
}
