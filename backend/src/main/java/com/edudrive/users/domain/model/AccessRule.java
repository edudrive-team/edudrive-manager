package com.edudrive.users.domain.model;

/**
 * Qui peut agir, selon son rôle et son lien avec la leçon. Le personnel (ADMIN, SECRETARY) agit sur
 * tout ; les autres seulement sur ce qui les concerne.
 */
public enum AccessRule {
  /** Tout utilisateur actif. */
  ANY_USER,
  /** ADMIN et SECRETARY. */
  STAFF,
  /** Le personnel, ou l'élève concerné. */
  STAFF_OR_OWN_STUDENT,
  /** Le personnel, ou le moniteur affecté. */
  STAFF_OR_OWN_INSTRUCTOR,
  /** Le personnel, l'élève concerné, le moniteur affecté ou le moniteur référent de l'élève. */
  STAFF_OR_PARTICIPANT;

  /** Ce dont la règle a besoin, lu par l'adaptateur avant de décider. */
  public record Context(
      UserRole role, boolean isTheStudent, boolean isTheInstructor, boolean isTheReferent) {}

  public boolean allows(Context c) {
    boolean staff = c.role() == UserRole.ADMIN || c.role() == UserRole.SECRETARY;
    boolean student = c.role() == UserRole.STUDENT && c.isTheStudent();
    boolean instructor =
        c.role() == UserRole.INSTRUCTOR && (c.isTheInstructor() || c.isTheReferent());
    return switch (this) {
      case ANY_USER -> true;
      case STAFF -> staff;
      case STAFF_OR_OWN_STUDENT -> staff || student;
      case STAFF_OR_OWN_INSTRUCTOR ->
          staff || (c.role() == UserRole.INSTRUCTOR && c.isTheInstructor());
      case STAFF_OR_PARTICIPANT -> staff || student || instructor;
    };
  }
}
