package com.edudrive.booking.domain.port;

import java.util.UUID;

/** Port requis de M1 : aucun identifiant HTTP fourni par le client ne vaut authentification. */
public interface StudentAccess {
  enum Permission {
    VIEW_TYPES,
    MANAGE_TYPES,
    REQUEST_LESSON,
    VIEW_LESSON,
    SCHEDULE_LESSON,
    CONFIRM_LESSON,
    RUN_LESSON,
    CANCEL_LESSON,
    RESCHEDULE_LESSON,
    ARBITRATE,
    DECLARE_ABSENCE,
    OVERRIDE_BALANCE,
    MANAGE_AVAILABILITY,
    REQUEST_LEAVE,
    APPROVE_LEAVE,
    VIEW_CALENDAR,
    VIEW_GLOBAL_CALENDAR
  }

  UUID resolveActor(String authenticatedPrincipalName);

  void requirePermission(UUID actor, Permission permission, UUID student, UUID assignedInstructor);

  void requireEligibleStudent(UUID actor, UUID student, String licenseCategory);

  void requireQualifiedInstructor(UUID actor, UUID instructor, String licenseCategory);
}
