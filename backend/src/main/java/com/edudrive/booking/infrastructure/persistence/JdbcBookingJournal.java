package com.edudrive.booking.infrastructure.persistence;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import com.edudrive.planning.application.service.PlanningFacts;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JdbcBookingJournal implements BookingJournal, LessonEvents {
  private final JdbcTemplate jdbc;
  private final PlanningFacts facts;

  public JdbcBookingJournal(JdbcTemplate jdbc, PlanningFacts facts) {
    this.jdbc = jdbc;
    this.facts = facts;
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
    UUID eventId = UUID.randomUUID();
    facts.recordWithId(
        eventId, l.getId(), type, l.getVersion(), l.getStudentId(), l.getInstructorId());
    jdbc.update(
        "insert into booking_events(id,lesson_id,event_type,status,lesson_version,occurred_at)"
            + " values(?,?,?,?,?,?)",
        eventId,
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
    int inserted =
        jdbc.update(
            "insert into booking_events(id,lesson_id,event_type,status,lesson_version,occurred_at)"
                + " values(?,?,?,?,?,?) on conflict(id) do nothing",
            eventId,
            l.getId(),
            "VehicleUnavailableAffectsLesson",
            l.getStatus().name(),
            l.getVersion(),
            at);
    if (inserted == 1)
      facts.recordWithId(
          eventId,
          l.getId(),
          "VehicleUnavailableAffectsLesson",
          l.getVersion(),
          l.getStudentId(),
          l.getInstructorId());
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
