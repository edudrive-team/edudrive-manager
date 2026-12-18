package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.UserAccounts;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Mot de passe oublié (cahier §3.1.1) : code reçu par email ou SMS, puis nouveau mot de passe. */
@Service
public class PasswordResetService {
  private final UserAccounts users;
  private final StudentAccountService accounts;
  private final OneTimeCodeService codes;
  private final CodeDelivery delivery;
  private final RefreshTokenService refreshTokens;
  private final AuthAudit audit;
  private final TransactionTemplate transaction;

  public PasswordResetService(
      UserAccounts users,
      StudentAccountService accounts,
      OneTimeCodeService codes,
      CodeDelivery delivery,
      RefreshTokenService refreshTokens,
      AuthAudit audit,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.accounts = accounts;
    this.codes = codes;
    this.delivery = delivery;
    this.refreshTokens = refreshTokens;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * Même réponse que le compte existe ou non. Seul un compte ACTIVE reçoit un code : un compte en
   * attente s'active, un compte désactivé reste fermé.
   */
  public void request(String identifier) {
    delivery.requireAvailable();
    transaction.executeWithoutResult(
        t ->
            users
                .findByIdentifier(identifier)
                .flatMap(u -> users.findForUpdate(u.id()))
                .filter(u -> u.status() == UserStatus.ACTIVE)
                .filter(u -> codes.canIssue(u.id(), CodePurpose.PASSWORD_RESET))
                .ifPresent(u -> codes.issue(u, CodePurpose.PASSWORD_RESET)));
  }

  /**
   * Le mot de passe est contrôlé et haché avant de toucher au code : une erreur de saisie ne
   * consomme pas d'essai. Toutes les sessions sont fermées, et un blocage temporaire est levé.
   */
  public void confirm(String identifier, String code, String newPassword) {
    String hash = accounts.checkAndHash(newPassword);
    boolean done =
        Boolean.TRUE.equals(
            transaction.execute(
                t ->
                    users
                        .findByIdentifier(identifier)
                        .flatMap(u -> users.findForUpdate(u.id()))
                        .filter(u -> u.status() == UserStatus.ACTIVE)
                        .map(
                            u -> {
                              if (!codes.consume(u.id(), CodePurpose.PASSWORD_RESET, code, true)) {
                                audit.passwordResetFailed(u.id());
                                return false;
                              }
                              users.updatePassword(u.id(), hash);
                              users.saveLoginGuard(u.id(), LoginGuard.CLEAR);
                              refreshTokens.revokeAll(u.id());
                              audit.passwordReset(u.id());
                              return true;
                            })
                        .orElse(false)));
    if (!done)
      throw new ApiException(
          ApiException.Kind.INVALID,
          "INVALID_CODE",
          "Code incorrect ou expiré. Demander un nouveau code si besoin.");
  }
}
