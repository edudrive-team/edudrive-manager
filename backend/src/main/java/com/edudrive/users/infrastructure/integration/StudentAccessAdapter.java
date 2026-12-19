package com.edudrive.users.infrastructure.integration;

import static com.edudrive.users.domain.model.AccessRule.*;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.StudentAccess;
import com.edudrive.users.domain.model.AccessRule;
import com.edudrive.users.domain.model.StudentStatus;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Fournit à M2 l'identité et les droits (port StudentAccess). Lit l'état courant en base à chaque
 * appel : une désactivation ou un changement de rôle s'applique tout de suite, sans attendre la fin
 * du jeton d'accès. Rejoint la transaction de M2.
 */
@Component
public class StudentAccessAdapter implements StudentAccess {
  /** Matrice RBAC : chaque permission de M2 reçoit une règle. Une permission oubliée échoue. */
  static final Map<Permission, AccessRule> RULES = new EnumMap<>(Permission.class);

  static {
    RULES.put(Permission.VIEW_TYPES, ANY_USER);
    for (var p :
        new Permission[] {
          Permission.MANAGE_TYPES,
          Permission.SCHEDULE_LESSON,
          Permission.ARBITRATE,
          Permission.OVERRIDE_BALANCE,
          Permission.APPROVE_LEAVE,
          Permission.VIEW_GLOBAL_CALENDAR
        }) RULES.put(p, STAFF);
    for (var p :
        new Permission[] {
          Permission.REQUEST_LESSON,
          Permission.CONFIRM_LESSON,
          Permission.CANCEL_LESSON,
          Permission.RESCHEDULE_LESSON
        }) RULES.put(p, STAFF_OR_OWN_STUDENT);
    for (var p :
        new Permission[] {
          Permission.RUN_LESSON,
          Permission.DECLARE_ABSENCE,
          Permission.MANAGE_AVAILABILITY,
          Permission.REQUEST_LEAVE
        }) RULES.put(p, STAFF_OR_OWN_INSTRUCTOR);
    RULES.put(Permission.VIEW_LESSON, STAFF_OR_PARTICIPANT);
    RULES.put(Permission.VIEW_CALENDAR, STAFF_OR_PARTICIPANT);
  }

  private final UserAccounts users;
  private final StudentProfiles profiles;
  private final AuditTrail audit;

  public StudentAccessAdapter(UserAccounts users, StudentProfiles profiles, AuditTrail audit) {
    this.users = users;
    this.profiles = profiles;
    this.audit = audit;
  }

  /** IllegalArgumentException : M2 la traduit en 401 INVALID_PRINCIPAL. */
  @Override
  public UUID resolveActor(String principalName) {
    UUID id = UUID.fromString(principalName);
    users
        .findById(id)
        .filter(u -> u.status() == UserStatus.ACTIVE)
        .orElseThrow(() -> new IllegalArgumentException("Compte absent ou inactif"));
    return id;
  }

  @Override
  public void requirePermission(
      UUID actor, Permission permission, UUID student, UUID assignedInstructor) {
    UserAccount user = activeUser(actor).orElseThrow(StudentAccessAdapter::denied);
    AccessRule rule = Objects.requireNonNull(RULES.get(permission), permission.name());
    boolean isTheReferent =
        user.role() == UserRole.INSTRUCTOR
            && student != null
            && profiles
                .find(student)
                .map(p -> actor.equals(p.referentInstructorId()))
                .orElse(false);
    var context =
        new AccessRule.Context(
            user.role(), actor.equals(student), actor.equals(assignedInstructor), isTheReferent);
    if (!rule.allows(context)) throw denied();
    if (permission == Permission.OVERRIDE_BALANCE) traceOverride(actor, student, assignedInstructor);
  }

  /** Le cahier §3.4.1 demande de tracer les dérogations ; même transaction que l'opération de M2. */
  private void traceOverride(UUID actor, UUID student, UUID instructor) {
    Map<String, Object> details = new HashMap<>();
    details.put("instructorId", instructor == null ? null : instructor.toString());
    audit.record(
        new AuditEntry(
            actor,
            "PACKAGES",
            "BALANCE_OVERRIDE",
            "STUDENT",
            student == null ? null : student.toString(),
            null,
            details));
  }

  @Override
  public void requireEligibleStudent(UUID actor, UUID student, String licenseCategory) {
    boolean eligible =
        student != null
            && activeUser(student).filter(u -> u.role() == UserRole.STUDENT).isPresent()
            && profiles
                .find(student)
                .filter(p -> p.status() == StudentStatus.ACTIVE)
                .filter(p -> p.licenseCategory().equals(licenseCategory))
                .isPresent();
    if (!eligible)
      throw new BookingException(
          BookingException.Kind.CONFLICT,
          "STUDENT_NOT_ELIGIBLE",
          "Élève inactif, dossier suspendu ou catégorie de permis différente.");
  }

  /** licenseCategory null : seul le rôle de moniteur actif est vérifié (disponibilités). */
  @Override
  public void requireQualifiedInstructor(UUID actor, UUID instructor, String licenseCategory) {
    boolean qualified =
        instructor != null
            && activeUser(instructor).filter(u -> u.role() == UserRole.INSTRUCTOR).isPresent()
            && (licenseCategory == null || users.teaches(instructor, licenseCategory));
    if (!qualified)
      throw new BookingException(
          BookingException.Kind.CONFLICT,
          "INSTRUCTOR_NOT_QUALIFIED",
          "Moniteur inactif ou non habilité pour cette catégorie.");
  }

  private Optional<UserAccount> activeUser(UUID id) {
    return id == null
        ? Optional.empty()
        : users.findById(id).filter(u -> u.status() == UserStatus.ACTIVE);
  }

  private static BookingException denied() {
    return new BookingException(BookingException.Kind.FORBIDDEN, "ACCESS_DENIED", "Droits insuffisants.");
  }
}
