package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.domain.model.ContactChange;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.ContactState;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.domain.port.AccountVerification;
import com.edudrive.users.domain.port.PendingContacts;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Invitations et changements d'email ou de téléphone. La table users ne contient que des contacts
 * confirmés, sauf celui d'un compte PENDING, que son lien d'activation confirmera : connexion et envois
 * ne connaissent donc jamais un contact en attente.
 */
@Service
public class ContactService {
  private final UserAccounts users;
  private final AccountDirectory directory;
  private final PendingContacts pending;
  private final AccountVerification verification;
  private final AccountAudit audit;
  private final Clock clock;
  private final TransactionTemplate transaction;

  public ContactService(
      UserAccounts users,
      AccountDirectory directory,
      PendingContacts pending,
      AccountVerification verification,
      AccountAudit audit,
      Clock clock,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.directory = directory;
    this.pending = pending;
    this.verification = verification;
    this.audit = audit;
    this.clock = clock;
    this.transaction = new TransactionTemplate(transactions);
  }

  public ContactState state(UUID id) {
    return pending.of(id);
  }

  // ---- Création par l'école ----

  /** Contact à enregistrer sur un compte créé par l'école : celui qui recevra l'invitation. */
  ContactChange forInvitation(ContactChange wanted) {
    verification.requireAvailable();
    if (wanted.email() == null || wanted.phone() == null) return wanted;
    return new ContactChange(wanted.firstName(), wanted.lastName(), wanted.email(), null);
  }

  /** Compte qui vient d'être créé. Le téléphone donné en plus de l'email reste à confirmer. */
  void welcome(UUID actor, UserAccount created, ContactChange wanted) {
    if (created.phone() == null && wanted.phone() != null)
      request(actor, created, Type.PHONE, wanted.phone());
    invite(actor, created, true);
  }

  public void resendInvitation(UUID actor, UUID id) {
    verification.requireAvailable();
    transaction.executeWithoutResult(
        t -> {
          var account = locked(id);
          if (account.status() != UserStatus.PENDING)
            throw new ApiException(
                ApiException.Kind.CONFLICT, "NOT_PENDING", "Ce compte n'attend pas d'activation.");
          if (!invite(actor, account, false)) throw tooSoon();
        });
  }

  private boolean invite(UUID actor, UserAccount account, boolean newDestination) {
    if (!verification.invite(account, newDestination)) return false;
    pending.invited(account.id(), clock.instant());
    audit.record(actor, "INVITATION_SENT", account.id(), new Diff());
    return true;
  }

  // ---- Modification ----

  /**
   * Enregistre le nom tout de suite, mais un nouvel email ou téléphone seulement en attente. Renvoie ce
   * qui a réellement été enregistré. Un contact retiré l'est tout de suite : il n'y a rien à vérifier.
   */
  ContactChange apply(UUID actor, UserAccount before, long expectedVersion, ContactChange wanted) {
    boolean unverified = before.status() == UserStatus.PENDING;
    ContactChange saved = unverified ? invitable(wanted) : confirmedOnly(before, wanted);
    if (saved.email() == null && saved.phone() == null)
      throw new ApiException(
          ApiException.Kind.CONFLICT,
          "CONTACT_NOT_CONFIRMED",
          "Confirmer d'abord le nouveau contact avant de retirer l'ancien.");
    if (!directory.updateContact(before.id(), expectedVersion, saved)) throw stale();

    ContactState state = pending.of(before.id());
    for (Type type : Type.values()) {
      String value = value(wanted, type), now = value(saved, type);
      if (value == null) {
        // Retiré : la demande en cours sur ce contact n'a plus de sens.
        if (value(before, type) != null && state.pending(type) != null) cancel(actor, before, type);
      } else if (value.equals(now)) {
        // Inchangé : une demande en cours le reste. Compte PENDING : il reçoit déjà l'invitation.
        if (unverified && state.pending(type) != null) cancel(actor, before, type);
      } else if (!value.equals(state.pending(type))) request(actor, before, type, value);
      if (!unverified && value(before, type) != null && now == null)
        verification.contactReplaced(before, type);
    }

    boolean moved =
        !Objects.equals(before.email(), saved.email()) || !Objects.equals(before.phone(), saved.phone());
    if (unverified && moved) {
      // L'ancien lien est parti à une adresse abandonnée, sans doute mal saisie.
      verification.requireAvailable();
      invite(actor, users.findById(before.id()).orElseThrow(), true);
    }
    return saved;
  }

  /** Vrai si cette modification demande un nouveau contact ou en retire un. */
  boolean changes(UserAccount before, ContactChange wanted) {
    ContactState state = pending.of(before.id());
    for (Type type : Type.values()) {
      String value = value(wanted, type);
      if (!Objects.equals(value, value(before, type))
          && (value == null || !value.equals(state.pending(type)))) return true;
    }
    return false;
  }

  /** Compte jamais activé : un seul contact, qui reçoit l'invitation ; l'autre attend. */
  private static ContactChange invitable(ContactChange wanted) {
    return wanted.email() == null
        ? wanted
        : new ContactChange(wanted.firstName(), wanted.lastName(), wanted.email(), null);
  }

  private static ContactChange confirmedOnly(UserAccount before, ContactChange wanted) {
    return new ContactChange(
        wanted.firstName(),
        wanted.lastName(),
        wanted.email() == null ? null : before.email(),
        wanted.phone() == null ? null : before.phone());
  }

  private void request(UUID actor, UserAccount account, Type type, String value) {
    requireFree(account.id(), type, value);
    verification.requireAvailable();
    pending.request(account.id(), type, value, clock.instant());
    // L'ancien code a été envoyé à une autre adresse : il ne doit pas confirmer celle-ci.
    verification.closeCode(account.id(), type);
    audit.record(
        actor,
        "CONTACT_CHANGE_REQUESTED",
        account.id(),
        new Diff().field(field(type), value(account, type), value));
    // Compte jamais activé : le titulaire demandera le code une fois connecté. Plafond atteint : la
    // demande est gardée, le code se redemande plus tard.
    if (account.status() != UserStatus.PENDING && verification.sendCode(account, type, value, true))
      audit.record(actor, "CONTACT_CODE_SENT", account.id(), new Diff());
  }

  /** Dit tout de suite qu'un contact est pris, plutôt qu'au moment de le confirmer. */
  private void requireFree(UUID id, Type type, String value) {
    if (users.findByIdentifier(value).filter(u -> !u.id().equals(id)).isPresent())
      throw new ApiException(
          ApiException.Kind.CONFLICT,
          "CONTACT_ALREADY_USED",
          "Cet email ou ce numéro est déjà utilisé par un autre compte.",
          field(type));
  }

  // ---- Confirmation ----

  /** Nouveau code, envoyé au contact en attente. */
  public void sendCode(UUID actor, UUID id, Type type) {
    verification.requireAvailable();
    transaction.executeWithoutResult(
        t -> {
          var account = activated(id);
          if (!verification.sendCode(account, type, requirePending(id, type), false)) throw tooSoon();
          audit.record(actor, "CONTACT_CODE_SENT", id, new Diff());
        });
  }

  /** Le code prouve l'accès au nouveau contact, qui remplace alors l'ancien. */
  public void confirm(UUID actor, UUID id, Type type, String code) {
    boolean done =
        saving(
            transaction,
            () -> {
              var before = activated(id);
              String value = requirePending(id, type);
              if (!verification.checkCode(id, type, code)) {
                audit.record(actor, "CONTACT_CHANGE_FAILED", id, new Diff());
                return false; // validé quand même : l'essai doit être compté
              }
              var saved =
                  new ContactChange(
                      before.firstName(),
                      before.lastName(),
                      type == Type.EMAIL ? value : before.email(),
                      type == Type.PHONE ? value : before.phone());
              if (!directory.updateContact(id, before.version(), saved)) throw stale();
              pending.remove(id, type);
              if (value(before, type) != null) verification.contactReplaced(before, type);
              audit.record(
                  actor,
                  "CONTACT_CHANGE_CONFIRMED",
                  id,
                  new Diff().field(field(type), value(before, type), value));
              return true;
            });
    if (!done)
      throw new ApiException(
          ApiException.Kind.INVALID,
          "INVALID_CODE",
          "Code incorrect ou expiré. Demander un nouveau code si besoin.");
  }

  public void cancelChange(UUID actor, UUID id, Type type) {
    transaction.executeWithoutResult(
        t -> {
          var account = locked(id);
          requirePending(id, type);
          cancel(actor, account, type);
        });
  }

  private void cancel(UUID actor, UserAccount account, Type type) {
    String value = pending.of(account.id()).pending(type);
    pending.remove(account.id(), type);
    verification.closeCode(account.id(), type);
    audit.record(
        actor, "CONTACT_CHANGE_CANCELLED", account.id(), new Diff().field(field(type), value, null));
  }

  private UserAccount locked(UUID id) {
    return users.findForUpdate(id).orElseThrow(() -> notFound("Compte"));
  }

  private UserAccount activated(UUID id) {
    var account = locked(id);
    if (account.status() == UserStatus.PENDING)
      throw new ApiException(
          ApiException.Kind.CONFLICT,
          "ACCOUNT_NOT_VERIFIED",
          "Le compte doit d'abord être activé par son titulaire.");
    return account;
  }

  private String requirePending(UUID id, Type type) {
    String value = pending.of(id).pending(type);
    if (value == null)
      throw new ApiException(
          ApiException.Kind.CONFLICT, "NO_PENDING_CONTACT", "Aucun changement à confirmer.");
    return value;
  }

  private static ApiException tooSoon() {
    return new ApiException(
        ApiException.Kind.TOO_MANY_REQUESTS,
        "CODE_RECENTLY_SENT",
        "Un message vient d'être envoyé. Patienter une minute ; 10 envois par jour au maximum.");
  }

  private static String field(Type type) {
    return type == Type.EMAIL ? "email" : "phone";
  }

  private static String value(ContactChange c, Type type) {
    return type == Type.EMAIL ? c.email() : c.phone();
  }

  private static String value(UserAccount a, Type type) {
    return type == Type.EMAIL ? a.email() : a.phone();
  }
}
