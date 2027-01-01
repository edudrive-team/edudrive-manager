package com.edudrive.administration.domain.model;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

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
    List<MeetingPoint> meetingPoints,
    List<Integer> reminderDays,
    Instant updatedAt,
    UUID updatedBy,
    long version) {
  public static final int MAX_REMINDERS = 5;
  public static final int MAX_REMINDER_DAY = 90;

  public SchoolSettings {
    requiredDocuments =
        requiredDocuments.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(requiredDocuments));
    if (requiredDocuments.contains(DocumentType.OTHER))
      throw new SettingsRuleException(
          "INVALID_REQUIRED_DOCUMENT", "« Autre » ne peut pas être une pièce obligatoire.");

    meetingPoints = List.copyOf(meetingPoints);
    if (meetingPoints.size() > MeetingPoint.MAX_PER_SCHOOL)
      throw new SettingsRuleException(
          "INVALID_MEETING_POINT", MeetingPoint.MAX_PER_SCHOOL + " lieux de rendez-vous maximum.");
    if (repeated(meetingPoints, MeetingPoint::id) || repeated(meetingPoints, p -> p.name().toLowerCase(Locale.ROOT)))
      throw new SettingsRuleException("INVALID_MEETING_POINT", "Deux lieux de rendez-vous portent le même nom.");

    reminderDays = reminderDays.stream().sorted().toList();
    if (reminderDays.size() > MAX_REMINDERS
        || repeated(reminderDays, d -> d)
        || reminderDays.stream().anyMatch(d -> d < 0 || d > MAX_REMINDER_DAY))
      throw new SettingsRuleException(
          "INVALID_REMINDER_DAYS",
          MAX_REMINDERS + " relances maximum, à des jours différents, de 0 à " + MAX_REMINDER_DAY + ".");
  }

  /** Vrai si deux éléments ont la même clé. */
  private static <T> boolean repeated(List<T> items, Function<T, ?> key) {
    return items.stream().map(key).distinct().count() != items.size();
  }
}
