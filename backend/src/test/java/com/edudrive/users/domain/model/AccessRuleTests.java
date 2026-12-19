package com.edudrive.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.users.domain.model.AccessRule.Context;
import org.junit.jupiter.api.Test;

class AccessRuleTests {
  private static Context as(UserRole role, boolean student, boolean instructor, boolean referent) {
    return new Context(role, student, instructor, referent);
  }

  @Test
  void staffIsAllowedEverywhere() {
    for (AccessRule rule : AccessRule.values())
      for (UserRole role : new UserRole[] {UserRole.ADMIN, UserRole.SECRETARY})
        assertThat(rule.allows(as(role, false, false, false))).as(rule + " " + role).isTrue();
  }

  @Test
  void studentActsOnlyForHimself() {
    assertThat(AccessRule.STAFF_OR_OWN_STUDENT.allows(as(UserRole.STUDENT, true, false, false)))
        .isTrue();
    assertThat(AccessRule.STAFF_OR_OWN_STUDENT.allows(as(UserRole.STUDENT, false, false, false)))
        .isFalse();
    assertThat(AccessRule.STAFF.allows(as(UserRole.STUDENT, true, false, false))).isFalse();
  }

  @Test
  void aRoleFlagNeverServesAnotherRole() {
    // Un élève n'est jamais « moniteur affecté », un moniteur jamais « l'élève ».
    assertThat(AccessRule.STAFF_OR_OWN_INSTRUCTOR.allows(as(UserRole.STUDENT, false, true, false)))
        .isFalse();
    assertThat(AccessRule.STAFF_OR_OWN_STUDENT.allows(as(UserRole.INSTRUCTOR, true, false, false)))
        .isFalse();
  }

  @Test
  void referentMaySeeButNotRunTheLesson() {
    var referent = as(UserRole.INSTRUCTOR, false, false, true);
    assertThat(AccessRule.STAFF_OR_PARTICIPANT.allows(referent)).isTrue();
    assertThat(AccessRule.STAFF_OR_OWN_INSTRUCTOR.allows(referent)).isFalse();
    assertThat(AccessRule.STAFF_OR_PARTICIPANT.allows(as(UserRole.INSTRUCTOR, false, false, false)))
        .isFalse();
  }
}
