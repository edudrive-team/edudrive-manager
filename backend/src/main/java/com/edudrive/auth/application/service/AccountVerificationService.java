package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.port.EmailChangeNotice;
import com.edudrive.users.domain.model.ContactIdentifier;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.AccountVerification;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Codes et liens à usage unique au service de la gestion des comptes. */
@Service
public class AccountVerificationService implements AccountVerification {
  private final OneTimeCodeService codes;
  private final CodeDelivery delivery;
  private final ApplicationEventPublisher events;

  public AccountVerificationService(
      OneTimeCodeService codes, CodeDelivery delivery, ApplicationEventPublisher events) {
    this.codes = codes;
    this.delivery = delivery;
    this.events = events;
  }

  @Override
  public void requireAvailable() {
    delivery.requireAvailable();
  }

  @Override
  public boolean invite(UserAccount account, boolean newDestination) {
    // Même si l'envoi est refusé : un lien parti à une ancienne adresse ne doit plus servir.
    if (newDestination) codes.close(account.id(), CodePurpose.INVITATION);
    if (!allowed(account.id(), CodePurpose.INVITATION, newDestination)) return false;
    codes.close(account.id(), CodePurpose.ACTIVATION);
    codes.issue(account, CodePurpose.INVITATION);
    return true;
  }

  @Override
  public boolean sendCode(
      UserAccount account, Type type, String newValue, boolean newDestination) {
    var purpose = purpose(type);
    if (!allowed(account.id(), purpose, newDestination)) return false;
    codes.issueTo(new ContactIdentifier(type, newValue), account, purpose);
    return true;
  }

  private boolean allowed(UUID id, CodePurpose purpose, boolean newDestination) {
    return newDestination ? codes.underDailyLimit(id, purpose) : codes.canIssue(id, purpose);
  }

  @Override
  public boolean checkCode(UUID userId, Type type, String code) {
    return codes.consume(userId, purpose(type), code, true);
  }

  @Override
  public void closeCode(UUID userId, Type type) {
    codes.close(userId, purpose(type));
  }

  @Override
  public void contactReplaced(UserAccount before, Type type) {
    codes.close(before.id(), CodePurpose.PASSWORD_RESET);
    if (type == Type.EMAIL)
      events.publishEvent(new EmailChangeNotice.Change(before.email(), before.firstName()));
  }

  private static CodePurpose purpose(Type type) {
    return type == Type.EMAIL ? CodePurpose.EMAIL_CHANGE : CodePurpose.PHONE_CHANGE;
  }
}
