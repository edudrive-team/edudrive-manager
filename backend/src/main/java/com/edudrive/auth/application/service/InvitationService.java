package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Compte créé par l'école : le titulaire ouvre le lien reçu et choisit son mot de passe, ce qui active
 * le compte. Le lien prouve l'accès au contact, aucun autre secret n'existe encore.
 */
@Service
public class InvitationService {
  private final UserAccounts users;
  private final StudentAccountService accounts;
  private final OneTimeCodeService codes;
  private final AuthAudit audit;
  private final TransactionTemplate transaction;

  public InvitationService(
      UserAccounts users,
      StudentAccountService accounts,
      OneTimeCodeService codes,
      AuthAudit audit,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.accounts = accounts;
    this.codes = codes;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /** Ne change rien : ouvrir le lien ne l'utilise pas. */
  public boolean usable(String token) {
    return Boolean.TRUE.equals(
        transaction.execute(
            t -> owner(token).flatMap(users::findById).filter(u -> invited(u, token)).isPresent()));
  }

  /** Faux si le lien ne sert plus. Refus WEAK_PASSWORD : le lien reste utilisable. */
  public boolean accept(String token, String password) {
    // Lien inconnu : pas de calcul BCrypt pour un visiteur quelconque.
    if (!usable(token)) return false;
    String hash = accounts.checkAndHash(password);
    return Boolean.TRUE.equals(
        transaction.execute(
            t -> {
              var user =
                  owner(token).flatMap(users::findForUpdate).filter(u -> invited(u, token));
              user.ifPresent(
                  u -> {
                    codes.close(u.id(), CodePurpose.INVITATION);
                    users.updatePassword(u.id(), hash);
                    users.saveLoginGuard(u.id(), LoginGuard.CLEAR);
                    users.activate(u.id());
                    audit.invitationAccepted(u.id());
                  });
              return user.isPresent();
            }));
  }

  private Optional<java.util.UUID> owner(String token) {
    return token == null || token.isBlank() || token.length() > 100
        ? Optional.empty()
        : codes.linkOwner(token);
  }

  private boolean invited(UserAccount user, String token) {
    return user.status() == UserStatus.PENDING
        && codes.linkUsable(user.id(), CodePurpose.INVITATION, token);
  }
}
