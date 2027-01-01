package com.edudrive.auth.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Changement de mot de passe par l'utilisateur connecté. */
@Service
public class PasswordChangeService {
  private final UserAccounts users;
  private final StudentAccountService accounts;
  private final PasswordVerifier passwords;
  private final RefreshTokenService refreshTokens;
  private final AuthAudit audit;
  private final TransactionTemplate transaction;

  public PasswordChangeService(
      UserAccounts users,
      StudentAccountService accounts,
      PasswordVerifier passwords,
      RefreshTokenService refreshTokens,
      AuthAudit audit,
      PlatformTransactionManager transactions) {
    this.users = users;
    this.accounts = accounts;
    this.passwords = passwords;
    this.refreshTokens = refreshTokens;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * L'ancien mot de passe est exigé : un téléphone laissé ouvert ne suffit pas à prendre le compte.
   * Toutes les sessions sont fermées, celle-ci comprise : l'application se reconnecte.
   */
  public void change(UUID me, String currentPassword, String newPassword) {
    var account = users.findById(me);
    if (!passwords.matches(currentPassword, account)) {
      transaction.executeWithoutResult(t -> audit.passwordChangeFailed(me));
      throw new ApiException(
          ApiException.Kind.INVALID, "INVALID_PASSWORD", "Mot de passe actuel incorrect.");
    }
    if (newPassword.equals(currentPassword))
      throw new ApiException(
          ApiException.Kind.INVALID, "SAME_PASSWORD",
          "Le nouveau mot de passe doit être différent de l'actuel.", "newPassword");
    String hash = accounts.checkAndHash(newPassword);
    transaction.executeWithoutResult(
        t -> {
          var locked = users.findForUpdate(me).orElseThrow();
          // Changé entre-temps par une autre session : refuser plutôt qu'écraser.
          if (!locked.passwordHash().equals(account.get().passwordHash()))
            throw new ApiException(
                ApiException.Kind.CONFLICT,
                "PASSWORD_CHANGED_ELSEWHERE",
                "Le mot de passe vient d'être modifié : se reconnecter.");
          users.updatePassword(me, hash);
          refreshTokens.revokeAll(me);
          audit.passwordChanged(me);
        });
  }
}
