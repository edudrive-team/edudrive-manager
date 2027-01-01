package com.edudrive.users.application.service;

import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Seul un administrateur crée ou modifie un compte administrateur. Sans cela, accorder STAFF_MANAGE à
 * un autre rôle lui permettrait de se donner tous les droits.
 */
@Component
public class AdminAccountGuard {
  private final UserAccounts users;

  public AdminAccountGuard(UserAccounts users) {
    this.users = users;
  }

  void check(UUID actor, UserRole target) {
    if (target != UserRole.ADMIN) return;
    if (users.findById(actor).filter(a -> a.role() == UserRole.ADMIN).isEmpty())
      throw new ApiException(
          ApiException.Kind.FORBIDDEN, "ADMIN_ACCOUNT_PROTECTED",
          "Seul un administrateur gère les comptes administrateur.");
  }
}
