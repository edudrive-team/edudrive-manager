package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.domain.model.AccountDeactivated;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Activation, désactivation et verrouillage des comptes par l'administrateur (§3.4.1). */
@Service
public class AccountStatusService {
  private final UserAccounts users;
  private final AccountDirectory directory;
  private final AccountAudit audit;
  private final AdminAccountGuard adminAccounts;
  private final ContactService contacts;
  private final ApplicationEventPublisher events;

  public AccountStatusService(
      UserAccounts users,
      AccountDirectory directory,
      AccountAudit audit,
      AdminAccountGuard adminAccounts,
      ContactService contacts,
      ApplicationEventPublisher events) {
    this.users = users;
    this.directory = directory;
    this.audit = audit;
    this.adminAccounts = adminAccounts;
    this.contacts = contacts;
    this.events = events;
  }

  @Transactional
  public void change(UUID actor, UUID id, UserStatus wanted) {
    if (wanted == null || wanted == UserStatus.PENDING)
      throw invalid("INVALID_STATUS", "Statut attendu : ACTIVE, DISABLED ou LOCKED.");
    if (actor.equals(id))
      throw invalid("SELF_STATUS", "Un administrateur ne change pas le statut de son propre compte.");
    var before = users.findForUpdate(id).orElseThrow(() -> notFound("Compte"));
    adminAccounts.check(actor, before.role());
    UserStatus status = wanted;
    if (wanted == UserStatus.ACTIVE && contacts.state(id).unverified()) {
      if (before.status() == UserStatus.PENDING)
        throw new ApiException(
            ApiException.Kind.CONFLICT,
            "ACCOUNT_NOT_VERIFIED",
            "Le compte s'active par le lien envoyé à son titulaire. Renvoyer l'invitation si besoin.");
      // Désactivé avant d'avoir été vérifié : il attend de nouveau son titulaire.
      status = UserStatus.PENDING;
    }
    directory.changeStatus(id, status);
    if (wanted == UserStatus.ACTIVE) users.saveLoginGuard(id, LoginGuard.CLEAR);
    else events.publishEvent(new AccountDeactivated(id));
    audit.record(
        actor, "ACCOUNT_STATUS_CHANGED", id, new Diff().field("status", before.status(), status));
  }
}
