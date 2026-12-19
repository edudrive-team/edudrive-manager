package com.edudrive.administration.domain.model;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** Configuration de l'auto-école (cahier §3.4.2). */
public record SchoolSettings(
    String name,
    String address,
    String phone,
    String email,
    OpeningHours openingHours,
    Set<DocumentType> requiredDocuments,
    int lowBalanceMinutes,
    int expiringWithinDays,
    Instant updatedAt,
    UUID updatedBy,
    long version) {

  public SchoolSettings {
    requiredDocuments =
        requiredDocuments.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(requiredDocuments));
    if (requiredDocuments.contains(DocumentType.OTHER))
      throw new SettingsRuleException(
          "INVALID_REQUIRED_DOCUMENT", "« Autre » ne peut pas être une pièce obligatoire.");
  }
}
