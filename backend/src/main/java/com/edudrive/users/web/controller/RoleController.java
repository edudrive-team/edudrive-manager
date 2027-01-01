package com.edudrive.users.web.controller;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.application.service.RolePermissionService;
import com.edudrive.users.application.service.RolePermissionService.RoleRights;
import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Droits par rôle (cahier §3.4.1). Réservé au rôle ADMIN, sans droit dédié (SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/roles")
@Tag(name = "M1 - Droits par rôle")
@SecurityRequirement(name = "bearerAuth")
public class RoleController {
  /** locked : droits accordés qu'on ne peut pas retirer. */
  public record RoleView(UserRole role, Set<Permission> permissions, Set<Permission> locked) {
    static RoleView of(RoleRights r) {
      return new RoleView(r.role(), r.granted(), r.locked());
    }
  }

  /** permissions : toutes celles qui existent, dans l'ordre d'affichage. */
  public record MatrixView(List<Permission> permissions, List<RoleView> roles) {
    static MatrixView of(List<RoleRights> roles) {
      return new MatrixView(List.of(Permission.values()), roles.stream().map(RoleView::of).toList());
    }
  }

  public record GrantInput(@NotNull Boolean granted) {}

  private final RolePermissionService roles;

  public RoleController(RolePermissionService roles) {
    this.roles = roles;
  }

  @GetMapping
  @Operation(summary = "Admin : droits de chaque rôle")
  public MatrixView matrix() {
    return MatrixView.of(roles.matrix());
  }

  @PutMapping("/{role}/permissions/{permission}")
  @Operation(
      summary = "Admin : accorder ou retirer un droit à un rôle ; effet immédiat, tracé dans l'audit",
      description = "409 PERMISSION_LOCKED : l'administrateur garde STAFF_MANAGE et SETTINGS_EDIT.")
  public MatrixView set(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UserRole role,
      @PathVariable Permission permission,
      @Valid @RequestBody GrantInput in) {
    return MatrixView.of(roles.set(me.id(), role, permission, in.granted()));
  }
}
