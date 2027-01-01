package com.edudrive.administration.domain.model;

import java.time.LocalDate;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Suivi d'une situation ouverte le jour J.
 *
 * @param lastStep dernière étape envoyée (0 pour la première), ou null
 */
public record ReminderCase(UUID id, LocalDate openedOn, Integer lastStep) {
  public enum Channel {
    PUSH,
    EMAIL
  }

  /** §3.3.2 : première relance en push, suivantes par email. */
  public static Channel channelOf(int step) {
    return step == 0 ? Channel.PUSH : Channel.EMAIL;
  }

  /**
   * Étape à envoyer aujourd'hui. Après une interruption du serveur, seule la plus récente part :
   * l'élève ne reçoit pas plusieurs relances le même jour.
   *
   * @param days jours après J, en ordre croissant
   */
  public OptionalInt stepDue(List<Integer> days, LocalDate today) {
    for (int step = days.size() - 1; step >= 0; step--) {
      if (today.isBefore(openedOn.plusDays(days.get(step)))) continue;
      return lastStep != null && lastStep >= step ? OptionalInt.empty() : OptionalInt.of(step);
    }
    return OptionalInt.empty();
  }
}
