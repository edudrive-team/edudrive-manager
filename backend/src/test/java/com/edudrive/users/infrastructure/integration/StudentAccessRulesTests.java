package com.edudrive.users.infrastructure.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.booking.domain.port.StudentAccess.Permission;
import com.edudrive.users.domain.model.AccessRule;
import org.junit.jupiter.api.Test;

class StudentAccessRulesTests {
  @Test
  void everyPermissionOfM2HasARule() {
    assertThat(StudentAccessAdapter.RULES).containsOnlyKeys(Permission.values());
  }

  @Test
  void sensitivePermissionsAreReservedToStaff() {
    for (var p :
        new Permission[] {
          Permission.OVERRIDE_BALANCE,
          Permission.ARBITRATE,
          Permission.MANAGE_TYPES,
          Permission.VIEW_GLOBAL_CALENDAR,
          Permission.APPROVE_LEAVE,
          Permission.SCHEDULE_LESSON
        }) assertThat(StudentAccessAdapter.RULES.get(p)).as(p.name()).isEqualTo(AccessRule.STAFF);
  }
}
