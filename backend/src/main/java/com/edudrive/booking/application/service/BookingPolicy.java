package com.edudrive.booking.application.service;

import com.edudrive.booking.domain.model.*;
import java.time.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Hypothèses isolées : délai en heures réelles et facturation réelle arrondie à la minute
 * supérieure.
 */
@Component
public class BookingPolicy {
  private final Clock clock;
  private final Duration notice;
  private final ZoneId zone;

  public BookingPolicy(
      Clock clock,
      @Value("${edudrive.booking.minimum-notice:PT48H}") String notice,
      @Value("${edudrive.planning.zone:Africa/Casablanca}") String zone) {
    this.clock = clock;
    this.notice = Duration.parse(notice);
    this.zone = ZoneId.of(zone);
    if (this.notice.isNegative())
      throw new IllegalArgumentException("Le délai de réservation ne peut pas être négatif.");
  }

  public OffsetDateTime now() {
    return OffsetDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
  }

  public ZoneId zone() {
    return zone;
  }

  public boolean meetsNotice(OffsetDateTime start) {
    return !start.isBefore(now().plus(notice));
  }

  public void requireNotice(OffsetDateTime start) {
    if (start == null || !meetsNotice(start))
      throw BookingException.invalid("Le délai minimal de réservation n'est pas respecté.");
  }

  public boolean isLate(Lesson lesson) {
    return now().isAfter(lesson.getStartTime().minusHours(24));
  }

  public int completedMinutes(Lesson lesson) {
    Duration actual = Duration.between(lesson.getActualStartTime(), lesson.getActualEndTime());
    long minutes = actual.toMinutes();
    return Math.toIntExact(actual.equals(Duration.ofMinutes(minutes)) ? minutes : minutes + 1);
  }
}
