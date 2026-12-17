package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import java.util.Optional;
import java.util.UUID;

/** Accès aux comptes pour les autres modules de M1. */
public interface UserAccounts {
  Optional<UserAccount> findById(UUID id);

  /** Email (sans tenir compte de la casse) ou numéro de téléphone. */
  Optional<UserAccount> findByIdentifier(String identifier);

  /** Verrouille la ligne jusqu'à la fin de la transaction. */
  Optional<UserAccount> findForUpdate(UUID id);

  void saveLoginGuard(UUID id, LoginGuard guard);
}
