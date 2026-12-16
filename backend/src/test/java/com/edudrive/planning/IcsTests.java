package com.edudrive.planning;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.application.service.BookingPolicy;
import com.edudrive.booking.domain.model.*;
import com.edudrive.planning.application.service.IcsExporter;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class IcsTests {
  final IcsExporter exporter =
      new IcsExporter(
          new BookingPolicy(
              Clock.fixed(Instant.parse("2030-01-01T00:00:00Z"), ZoneOffset.UTC),
              "PT48H",
              "Africa/Casablanca"));

  @Test
  void escapesTextAgainstCalendarInjection() {
    assertThat(IcsExporter.escape("A, B; C\\D\r\nBEGIN:VEVENT"))
        .isEqualTo("A\\, B\\; C\\\\D\\nBEGIN:VEVENT");
  }

  @Test
  void foldsAt75Utf8BytesWithoutBreakingCharacters() {
    String original = "SUMMARY:" + "é😀".repeat(50), folded = IcsExporter.fold(original);
    for (String line : folded.split("\r\n"))
      assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
    assertThat(folded.replace("\r\n ", "")).isEqualTo(original);
    assertThat(folded).doesNotContain("\uFFFD");
  }

  @Test
  void exportsUtcStableUidVersionAndCancellation() {
    UUID id = UUID.randomUUID();
    var start = OffsetDateTime.parse("2030-01-04T10:00:00+01:00");
    var type = new LessonType(UUID.randomUUID(), "Conduite, ville; centre", "B", 60);
    var lesson =
        new Lesson(
            id,
            type,
            start,
            start.plusHours(1),
            LessonStatus.CANCELLED,
            UUID.randomUUID(),
            null,
            null,
            null,
            null,
            7);
    String value = new String(exporter.export(List.of(lesson), List.of()), StandardCharsets.UTF_8);
    assertThat(value)
        .contains(
            "UID:" + id + "@lessons.edudrive\r\n",
            "SEQUENCE:7\r\n",
            "DTSTART:20300104T090000Z\r\n",
            "DTEND:20300104T100000Z\r\n",
            "STATUS:CANCELLED\r\n",
            "SUMMARY:Conduite\\, ville\\; centre\r\n")
        .endsWith("END:VCALENDAR\r\n");
    assertThat(value.replace("\r\n", "")).doesNotContain("\n", "\r");
  }

  @Test
  void exportsEmptyValidCalendar() {
    assertThat(new String(exporter.export(List.of(), List.of()), StandardCharsets.UTF_8))
        .contains("VERSION:2.0\r\n")
        .doesNotContain("BEGIN:VEVENT");
  }
}
