package com.edudrive.booking.infrastructure.persistence;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JdbcBookingJournal implements BookingJournal, LessonEvents {
  private final JdbcTemplate jdbc;

  public JdbcBookingJournal(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<Receipt> findCommand(UUID command) {
    return jdbc
        .query(
            "select actor_id,fingerprint,lesson_id from booking_commands where command_id=?",
            (r, n) ->
                new Receipt(r.getObject(1, UUID.class), r.getString(2), r.getObject(3, UUID.class)),
            command)
        .stream()
        .findFirst();
  }

  public void recordCommand(UUID command, UUID actor, String fingerprint, UUID lesson) {
    jdbc.update(
        "insert into booking_commands(command_id,actor_id,fingerprint,lesson_id) values(?,?,?,?)",
        command,
        actor,
        fingerprint,
        lesson);
  }

  public void recordEvent(Lesson l, String type, OffsetDateTime at) {
    jdbc.update(
        "insert into booking_events(id,lesson_id,event_type,status,lesson_version,occurred_at)"
            + " values(?,?,?,?,?,?)",
        UUID.randomUUID(),
        l.getId(),
        type,
        l.getStatus().name(),
        l.getVersion(),
        at);
  }

  public void recordVehicleUnavailability(UUID sourceEventId, Lesson l, OffsetDateTime at) {
    UUID eventId =
        UUID.nameUUIDFromBytes(
            (sourceEventId + ":" + l.getId()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    jdbc.update(
        "insert into booking_events(id,lesson_id,event_type,status,lesson_version,occurred_at)"
            + " values(?,?,?,?,?,?) on conflict(id) do nothing",
        eventId,
        l.getId(),
        "VehicleUnavailableAffectsLesson",
        l.getStatus().name(),
        l.getVersion(),
        at);
  }

  public List<Event> pendingEvents(int limit) {
    if (limit < 1 || limit > 1000)
      throw BookingException.invalid("La limite doit être comprise entre 1 et 1000.");
    return jdbc.query(
        "select id,lesson_id,event_type,status,lesson_version,occurred_at from booking_events where"
            + " delivered_at is null order by occurred_at,id limit ?",
        (r, n) ->
            new Event(
                r.getObject(1, UUID.class),
                r.getObject(2, UUID.class),
                r.getString(3),
                LessonStatus.valueOf(r.getString(4)),
                r.getLong(5),
                r.getObject(6, OffsetDateTime.class)),
        limit);
  }

  public void acknowledge(UUID id) {
    if (jdbc.update(
            "update booking_events set delivered_at=coalesce(delivered_at,now()) where id=?", id)
        == 0) throw BookingException.missing("Événement");
  }
}
