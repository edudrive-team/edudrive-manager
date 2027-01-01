package com.edudrive.administration.domain.model;

/**
 * Situations relancées (cahier §3.1.5, §3.3.1). Mêmes valeurs que la contrainte CHECK de
 * student_reminder_cases.kind. eventType : type de notification, réglable dans les préférences.
 */
public enum ReminderKind {
  PACKAGE_LOW_BALANCE("PACKAGE_REMINDER"),
  PACKAGE_EXHAUSTED("PACKAGE_REMINDER"),
  PACKAGE_EXPIRING("PACKAGE_REMINDER"),
  DOCUMENTS_MISSING("DOCUMENT_REMINDER"),
  DOCUMENTS_EXPIRING("DOCUMENT_REMINDER");

  private final String eventType;

  ReminderKind(String eventType) {
    this.eventType = eventType;
  }

  public String eventType() {
    return eventType;
  }
}
