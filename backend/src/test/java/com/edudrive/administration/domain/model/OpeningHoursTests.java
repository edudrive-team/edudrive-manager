package com.edudrive.administration.domain.model;

import static org.assertj.core.api.Assertions.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpeningHoursTests {
  private static OpeningHours.TimeRange r(String opens, String closes) {
    return new OpeningHours.TimeRange(LocalTime.parse(opens), LocalTime.parse(closes));
  }

  private static String refusal(Map<DayOfWeek, List<OpeningHours.TimeRange>> days) {
    try {
      new OpeningHours(days);
    } catch (SettingsRuleException e) {
      return e.getCode();
    }
    throw new AssertionError("Horaires acceptés à tort");
  }

  @Test
  void openFromOpeningIncludedToClosingExcludedWithALunchBreak() {
    var hours =
        new OpeningHours(Map.of(DayOfWeek.MONDAY, List.of(r("14:00", "19:00"), r("08:00", "12:00"))));
    assertThat(hours.isOpen(DayOfWeek.MONDAY, LocalTime.parse("08:00"))).isTrue();
    assertThat(hours.isOpen(DayOfWeek.MONDAY, LocalTime.parse("11:59"))).isTrue();
    assertThat(hours.isOpen(DayOfWeek.MONDAY, LocalTime.parse("12:00"))).isFalse();
    assertThat(hours.isOpen(DayOfWeek.MONDAY, LocalTime.parse("07:59"))).isFalse();
    assertThat(hours.isOpen(DayOfWeek.MONDAY, LocalTime.parse("19:00"))).isFalse();
    assertThat(hours.isOpen(DayOfWeek.SUNDAY, LocalTime.parse("10:00"))).isFalse();
    assertThat(hours.days().get(DayOfWeek.MONDAY).get(0).opens()).isEqualTo(LocalTime.parse("08:00"));
  }

  @Test
  void invalidRangesAreRefused() {
    assertThat(refusal(Map.of(DayOfWeek.MONDAY, List.of(r("19:00", "08:00")))))
        .isEqualTo("INVALID_OPENING_HOURS");
    assertThat(refusal(Map.of(DayOfWeek.MONDAY, List.of(r("08:00", "08:00")))))
        .isEqualTo("INVALID_OPENING_HOURS");
    assertThat(refusal(Map.of(DayOfWeek.MONDAY, List.of(r("08:00", "13:00"), r("12:00", "18:00")))))
        .isEqualTo("INVALID_OPENING_HOURS");
    assertThat(refusal(Map.of(DayOfWeek.MONDAY,
            List.of(r("08:00", "09:00"), r("10:00", "11:00"), r("12:00", "13:00"), r("14:00", "15:00"),
                r("16:00", "17:00")))))
        .isEqualTo("INVALID_OPENING_HOURS");
  }

  @Test
  void anEmptyDayIsClosed() {
    var hours = new OpeningHours(Map.of(DayOfWeek.SUNDAY, List.of()));
    assertThat(hours.days()).isEmpty();
  }
}
