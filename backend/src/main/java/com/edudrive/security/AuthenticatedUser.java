package com.edudrive.security;

import com.edudrive.users.domain.model.UserRole;
import java.security.Principal;
import java.util.Objects;
import java.util.UUID;

/** Utilisateur reconnu par son jeton. getName() vaut son UUID : c'est le contrat attendu par M2. */
public record AuthenticatedUser(UUID id, UserRole role) implements Principal {
  public AuthenticatedUser {
    Objects.requireNonNull(id);
    Objects.requireNonNull(role);
  }

  @Override
  public String getName() {
    return id.toString();
  }
}
