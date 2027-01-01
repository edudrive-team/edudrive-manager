package com.edudrive.auth.application.service;

import com.edudrive.auth.application.service.AuthService.LoginOutcome;
import com.edudrive.auth.domain.model.OAuthIdentity;
import com.edudrive.auth.domain.port.OAuthIdentities;
import com.edudrive.auth.domain.port.OAuthTokenVerifier;
import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.application.service.StudentAccountService.NewStudent;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.PersonName;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Connexion par un fournisseur d'identité tiers (cahier §3.1.1). Le compte est retrouvé par sa
 * liaison, sinon par l'email vérifié ; à défaut, un compte élève est créé. La session s'ouvre
 * ensuite comme après un mot de passe : mêmes refus, et TOTP pour un administrateur.
 */
@Service
public class OAuthLoginService {
  /** accountCreated : l'élève doit encore choisir sa catégorie dans son profil. */
  public record OAuthOutcome(LoginOutcome login, boolean accountCreated) {}

  private record Resolved(UUID userId, boolean created) {}

  /** Nom absent chez le fournisseur ou refusé par nos règles : à corriger dans le profil. */
  private static final String DEFAULT_FIRST_NAME = "Élève";

  private static final String DEFAULT_LAST_NAME = "À compléter";

  private final OAuthTokenVerifier verifier;
  private final OAuthIdentities identities;
  private final UserAccounts users;
  private final StudentAccountService students;
  private final AuthService auth;
  private final AuthAudit audit;
  private final TransactionTemplate transaction;

  /** Haché d'un mot de passe que personne ne connaît : « mot de passe oublié » en choisit un vrai. */
  private final String unknownPasswordHash;

  public OAuthLoginService(
      OAuthTokenVerifier verifier,
      OAuthIdentities identities,
      UserAccounts users,
      StudentAccountService students,
      AuthService auth,
      AuthAudit audit,
      PasswordEncoder passwords,
      PlatformTransactionManager transactions) {
    this.verifier = verifier;
    this.identities = identities;
    this.users = users;
    this.students = students;
    this.auth = auth;
    this.audit = audit;
    this.unknownPasswordHash = passwords.encode(UUID.randomUUID().toString());
    this.transaction = new TransactionTemplate(transactions);
  }

  public OAuthOutcome login(String idToken) {
    OAuthIdentity identity;
    Resolved resolved;
    try {
      // Hors transaction : la vérification peut appeler le fournisseur.
      identity = verifier.verify(idToken).orElseThrow(OAuthLoginService::invalidToken);
      if (!identity.emailVerified() || identity.email() == null)
        throw new ApiException(
            ApiException.Kind.UNAUTHENTICATED,
            "OAUTH_EMAIL_NOT_VERIFIED",
            "L'adresse email de ce compte n'est pas vérifiée par le fournisseur.");
      resolved = resolveOnce(identity);
    } catch (ApiException refused) {
      audit.loginFailed(null, refused.getCode());
      throw refused;
    }
    // Relu après la transaction : statut et rôle du moment.
    UserAccount account =
        users.findById(resolved.userId()).orElseThrow(OAuthLoginService::invalidToken);
    return new OAuthOutcome(
        auth.loginWithProvider(account, identity.provider()), resolved.created());
  }

  private Resolved resolveOnce(OAuthIdentity identity) {
    try {
      return transaction.execute(t -> resolve(identity));
    } catch (DataIntegrityViolationException concurrent) {
      // Double appui : l'autre requête vient de créer le compte ou la liaison, on les retrouve.
      return transaction.execute(t -> resolve(identity));
    }
  }

  private Resolved resolve(OAuthIdentity identity) {
    var linked = identities.findUserId(identity.provider(), identity.subject());
    if (linked.isPresent()) return new Resolved(linked.get(), false);

    var found = users.findByIdentifier(identity.email()).flatMap(u -> users.findForUpdate(u.id()));
    if (found.isEmpty()) return new Resolved(create(identity), true);

    UserAccount account = found.get();
    if (account.status() == UserStatus.PENDING && account.role() == UserRole.STUDENT)
      takeOver(account, identity);
    else if (account.status() != UserStatus.ACTIVE)
      return new Resolved(account.id(), false); // refusé ensuite, sans créer de liaison
    // Compte verrouillé ci-dessus : une requête simultanée a pu créer la liaison entre-temps.
    var subject = identities.findSubject(identity.provider(), account.id());
    if (subject.filter(identity.subject()::equals).isPresent())
      return new Resolved(account.id(), false);
    // Adresse réattribuée à une autre personne : elle n'hérite pas du compte du titulaire précédent.
    if (subject.isPresent())
      throw new ApiException(
          ApiException.Kind.FORBIDDEN,
          "OAUTH_ACCOUNT_MISMATCH",
          "Ce compte EduDrive est lié à un autre compte du fournisseur : adressez-vous au"
              + " secrétariat.");
    link(identity, account.id());
    return new Resolved(account.id(), false);
  }

  private UUID create(OAuthIdentity identity) {
    String email =
        ContactIdentifier.parse(identity.email())
            .map(ContactIdentifier::email)
            .orElseThrow(
                () ->
                    new ApiException(
                        ApiException.Kind.INVALID, "INVALID_IDENTIFIER", "Email invalide."));
    UserAccount created =
        students.create(
            new NewStudent(
                email,
                null,
                unknownPasswordHash,
                name(identity.givenName(), DEFAULT_FIRST_NAME),
                name(identity.familyName(), DEFAULT_LAST_NAME),
                students.defaultCategory()),
            UserStatus.ACTIVE);
    users.forgetPassword(created.id());
    audit.registered(created.id());
    link(identity, created.id());
    return created.id();
  }

  /**
   * Inscription jamais activée : le fournisseur prouve l'email, le compte est donc activé. Le mot de
   * passe est remplacé, car il a pu être choisi par quelqu'un qui connaissait seulement l'adresse.
   */
  private void takeOver(UserAccount pending, OAuthIdentity identity) {
    // Dossier ouvert par l'école : le nom saisi au guichet fait foi.
    boolean invited = users.invited(pending.id());
    users.updatePending(
        pending.id(),
        unknownPasswordHash,
        invited ? pending.firstName() : name(identity.givenName(), pending.firstName()),
        invited ? pending.lastName() : name(identity.familyName(), pending.lastName()));
    users.forgetPassword(pending.id());
    users.activate(pending.id());
    audit.activated(pending.id());
  }

  private void link(OAuthIdentity identity, UUID userId) {
    identities.link(identity.provider(), identity.subject(), userId);
    audit.oauthLinked(userId, identity.provider());
  }

  private static String name(String given, String fallback) {
    return PersonName.parse(given).map(PersonName::value).orElse(fallback);
  }

  private static ApiException invalidToken() {
    return new ApiException(
        ApiException.Kind.UNAUTHENTICATED,
        "INVALID_OAUTH_TOKEN",
        "Connexion refusée : jeton du fournisseur invalide ou expiré.");
  }
}
