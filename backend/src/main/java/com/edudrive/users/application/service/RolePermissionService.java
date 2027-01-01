package com.edudrive.users.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.RolePermissions;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Matrice rôle × droit (cahier §3.4.1). Une case à la fois : deux admins ne s'écrasent pas. */
@Service
@Transactional
public class RolePermissionService {
  public record RoleRights(UserRole role, Set<Permission> granted, Set<Permission> locked) {}

  /** L'élève n'a jamais accès à l'administration. */
  private static final List<UserRole> CONFIGURABLE =
      List.of(UserRole.ADMIN, UserRole.SECRETARY, UserRole.INSTRUCTOR);

  private final RolePermissions permissions;
  private final AuditTrail audit;

  public RolePermissionService(RolePermissions permissions, AuditTrail audit) {
    this.permissions = permissions;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public List<RoleRights> matrix() {
    return CONFIGURABLE.stream()
        .map(r -> new RoleRights(r, permissions.of(r), Permission.lockedFor(r)))
        .toList();
  }

  public List<RoleRights> set(UUID admin, UserRole role, Permission permission, boolean granted) {
    if (!CONFIGURABLE.contains(role))
      throw new ApiException(
          ApiException.Kind.INVALID, "ROLE_NOT_CONFIGURABLE",
          "Un élève n'a jamais de droit d'administration.");
    if (!granted && Permission.lockedFor(role).contains(permission))
      throw new ApiException(
          ApiException.Kind.CONFLICT, "PERMISSION_LOCKED",
          "Ce droit ne peut pas être retiré à l'administrateur.");
    boolean changed =
        granted ? permissions.grant(role, permission) : permissions.revoke(role, permission);
    if (changed)
      audit.record(
          new AuditEntry(
              admin, "USERS", "ROLE_PERMISSION_CHANGED", "ROLE", role.name(),
              Map.of(permission.name(), !granted), Map.of(permission.name(), granted)));
    return matrix();
  }
}
