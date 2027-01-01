package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserRole;
import java.util.Set;

/** Droits accordés à chaque rôle. */
public interface RolePermissions {
  /** Vide pour un rôle sans droit, dont l'élève. */
  Set<Permission> of(UserRole role);

  /** Faux si le droit était déjà accordé. */
  boolean grant(UserRole role, Permission permission);

  /** Faux si le droit n'était pas accordé. */
  boolean revoke(UserRole role, Permission permission);
}
