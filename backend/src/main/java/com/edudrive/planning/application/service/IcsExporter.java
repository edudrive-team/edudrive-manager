package com.edudrive.planning.application.service;

import com.edudrive.booking.application.service.BookingPolicy;
import com.edudrive.booking.domain.model.Lesson;
import com.edudrive.planning.domain.model.AdvancedPlanning.Session;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Component;

/** RFC 5545 : dates UTC, échappement du texte, CRLF et pliage à 75 octets UTF-8. */
@Component
public class IcsExporter {
  private static final DateTimeFormatter UTC =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
  private final BookingPolicy policy;

  public IcsExporter(BookingPolicy policy) {
    this.policy = policy;
  }

  public record ExamEntry(Session session, UUID registrationId, boolean registrationCancelled) {}

  public byte[] export(List<Lesson> lessons, List<Session> exams) {
    return exportEntries(lessons, exams.stream().map(s -> new ExamEntry(s, null, false)).toList());
  }

  /**
   * Un UID par inscription permet de conserver sa désinscription sans annuler les autres candidats.
   */
  public byte[] exportEntries(List<Lesson> lessons, List<ExamEntry> exams) {
    List<String> lines =
        new ArrayList<>(
            List.of(
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "PRODID:-//EduDrive//Planning M2//FR",
                "CALSCALE:GREGORIAN",
                "METHOD:PUBLISH"));
    for (var l : lessons) {
      String status = l.getStatus().name();
      event(
          lines,
          l.getId() + "@lessons.edudrive",
          l.getVersion(),
          l.getStartTime(),
          l.getEndTime(),
          l.getLessonType().getName(),
          "",
          status.equals("CANCELLED")
              ? "CANCELLED"
              : status.equals("REQUESTED") || status.equals("SCHEDULED")
                  ? "TENTATIVE"
                  : "CONFIRMED");
    }
    for (var entry : exams) {
      var s = entry.session();
      event(
          lines,
          (entry.registrationId() == null ? s.id() : entry.registrationId()) + "@exams.edudrive",
          s.version() + (entry.registrationCancelled() ? 1 : 0),
          s.startTime(),
          s.endTime(),
          "Examen pratique " + s.licenseCategory(),
          s.location(),
          s.status().equals("CANCELLED") || entry.registrationCancelled()
              ? "CANCELLED"
              : "CONFIRMED");
    }
    lines.add("END:VCALENDAR");
    StringBuilder result = new StringBuilder();
    lines.forEach(line -> result.append(fold(line)).append("\r\n"));
    return result.toString().getBytes(StandardCharsets.UTF_8);
  }

  private void event(
      List<String> lines,
      String uid,
      long version,
      OffsetDateTime start,
      OffsetDateTime end,
      String summary,
      String location,
      String status) {
    lines.addAll(
        List.of(
            "BEGIN:VEVENT",
            "UID:" + uid,
            "SEQUENCE:" + Math.max(0, version),
            "DTSTAMP:" + UTC.format(policy.now()),
            "DTSTART:" + UTC.format(start),
            "DTEND:" + UTC.format(end),
            "SUMMARY:" + escape(summary),
            "LOCATION:" + escape(location),
            "STATUS:" + status,
            "END:VEVENT"));
  }

  public static String escape(String text) {
    return text.replace("\\", "\\\\")
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .replace("\n", "\\n")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replaceAll("[\\p{Cntrl}&&[^\\t]]", "");
  }

  public static String fold(String line) {
    StringBuilder result = new StringBuilder();
    int bytes = 0;
    for (int offset = 0; offset < line.length(); ) {
      int cp = line.codePointAt(offset);
      String character = new String(Character.toChars(cp));
      int count = character.getBytes(StandardCharsets.UTF_8).length;
      if (bytes + count > 75) {
        result.append("\r\n ");
        bytes = 1;
      }
      result.append(character);
      bytes += count;
      offset += Character.charCount(cp);
    }
    return result.toString();
  }
}
