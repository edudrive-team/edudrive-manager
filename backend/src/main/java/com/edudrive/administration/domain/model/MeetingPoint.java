package com.edudrive.administration.domain.model;

import java.util.UUID;

/** Lieu de rendez-vous d'une leçon (cahier §3.4.2). L'identifiant ne change pas quand on le modifie. */
public record MeetingPoint(UUID id, String name, String address, double latitude, double longitude) {
  public static final int MAX_PER_SCHOOL = 20;

  public MeetingPoint {
    if (name == null || name.isBlank())
      throw new SettingsRuleException("INVALID_MEETING_POINT", "Chaque lieu de rendez-vous porte un nom.");
    // Écrit ainsi pour refuser aussi NaN.
    if (!(latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180))
      throw new SettingsRuleException(
          "INVALID_MEETING_POINT", name + " : latitude (-90 à 90) ou longitude (-180 à 180) invalide.");
  }
}
