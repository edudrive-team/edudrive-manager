package com.edudrive.administration.domain.model;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;

/** Horaires d'ouverture par jour ; plusieurs plages possibles (pause de midi). Jour absent = fermé. */
public record OpeningHours(Map<DayOfWeek, List<TimeRange>> days) {

  public record TimeRange(LocalTime opens, LocalTime closes) {}

  public static final int MAX_RANGES_PER_DAY = 4;

  public OpeningHours {
    var copy = new EnumMap<DayOfWeek, List<TimeRange>>(DayOfWeek.class);
    days.forEach(
        (day, ranges) -> {
          var sorted = new ArrayList<>(ranges);
          sorted.sort(Comparator.comparing(TimeRange::opens));
          if (sorted.size() > MAX_RANGES_PER_DAY)
            throw new SettingsRuleException(
                "INVALID_OPENING_HOURS", day + " : " + MAX_RANGES_PER_DAY + " plages maximum.");
          for (int i = 0; i < sorted.size(); i++) {
            var r = sorted.get(i);
            if (!r.opens().isBefore(r.closes()))
              throw new SettingsRuleException(
                  "INVALID_OPENING_HOURS", day + " : l'ouverture doit précéder la fermeture.");
            if (i > 0 && sorted.get(i - 1).closes().isAfter(r.opens()))
              throw new SettingsRuleException(
                  "INVALID_OPENING_HOURS", day + " : les plages se chevauchent.");
          }
          if (!sorted.isEmpty()) copy.put(day, List.copyOf(sorted));
        });
    days = Collections.unmodifiableMap(copy);
  }

  /** Ouverture incluse, fermeture exclue. */
  public boolean isOpen(DayOfWeek day, LocalTime time) {
    return days.getOrDefault(day, List.of()).stream()
        .anyMatch(r -> !time.isBefore(r.opens()) && time.isBefore(r.closes()));
  }
}
