package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.RolePermissions;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Sans cache : un droit retiré s'applique à la requête suivante, sur toutes les instances. */
@Repository
public class JdbcRolePermissions implements RolePermissions {
  private final JdbcTemplate jdbc;

  public JdbcRolePermissions(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Set<Permission> of(UserRole role) {
    var granted = EnumSet.noneOf(Permission.class);
    if (role == UserRole.STUDENT) return granted;
    var names =
        new HashSet<>(
            jdbc.queryForList(
                "select permission from role_permissions where role = ?", String.class, role.name()));
    // Un nom inconnu (version plus récente) n'accorde rien et ne bloque pas les connexions.
    Arrays.stream(Permission.values()).filter(p -> names.contains(p.name())).forEach(granted::add);
    return granted;
  }

  @Override
  public boolean grant(UserRole role, Permission permission) {
    return jdbc.update(
            "insert into role_permissions (role, permission) values (?, ?) on conflict do nothing",
            role.name(), permission.name())
        == 1;
  }

  @Override
  public boolean revoke(UserRole role, Permission permission) {
    return jdbc.update(
            "delete from role_permissions where role = ? and permission = ?",
            role.name(), permission.name())
        == 1;
  }
}
