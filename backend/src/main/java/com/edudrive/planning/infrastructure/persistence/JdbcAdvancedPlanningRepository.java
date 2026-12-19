package com.edudrive.planning.infrastructure.persistence;

import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import com.edudrive.planning.domain.port.*;
import java.sql.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.*;

@Repository
public class JdbcAdvancedPlanningRepository
    implements AdvancedPlanningRepository, PlanningAllocations, PlanningNotifications {
  private final JdbcTemplate db;
  private final ApplicationEventPublisher events;

  public JdbcAdvancedPlanningRepository(JdbcTemplate db, ApplicationEventPublisher events) {
    this.db = db;
    this.events = events;
  }

  private UUID id(ResultSet r, String column) throws SQLException {
    return r.getObject(column, UUID.class);
  }

  private OffsetDateTime time(ResultSet r, String column) throws SQLException {
    return r.getObject(column, OffsetDateTime.class);
  }

  private final RowMapper<WaitEntry> waitMapper =
      (r, n) ->
          new WaitEntry(
              id(r, "id"),
              id(r, "student_id"),
              id(r, "lesson_type_id"),
              id(r, "instructor_id"),
              id(r, "vehicle_id"),
              time(r, "from_time"),
              time(r, "to_time"),
              time(r, "created_at"),
              r.getString("status"));
  private final RowMapper<Flash> flashMapper =
      (r, n) ->
          new Flash(
              id(r, "id"),
              id(r, "lesson_type_id"),
              id(r, "instructor_id"),
              id(r, "vehicle_id"),
              time(r, "start_time"),
              time(r, "end_time"),
              time(r, "expires_at"),
              time(r, "created_at"),
              r.getString("status"),
              id(r, "lesson_id"),
              r.getLong("version"));
  private final RowMapper<Session> sessionMapper =
      (r, n) ->
          new Session(
              id(r, "id"),
              r.getString("license_category"),
              id(r, "instructor_id"),
              id(r, "vehicle_id"),
              time(r, "start_time"),
              time(r, "end_time"),
              r.getInt("capacity"),
              r.getString("location"),
              r.getString("status"),
              r.getLong("version"));
  private final RowMapper<Registration> registrationMapper =
      (r, n) ->
          new Registration(
              id(r, "id"),
              id(r, "session_id"),
              id(r, "student_id"),
              r.getString("status"),
              time(r, "created_at"));
  private final RowMapper<Event> eventMapper =
      (r, n) ->
          new Event(
              id(r, "id"),
              id(r, "entity_id"),
              r.getString("event_type"),
              r.getLong("entity_version"),
              id(r, "student_id"),
              id(r, "instructor_id"),
              time(r, "occurred_at"));

  public Optional<WaitEntry> waitEntry(UUID id) {
    return db.query("select * from planning_waitlist where id=?", waitMapper, id).stream()
        .findFirst();
  }

  public List<WaitEntry> waitEntries(UUID student) {
    return student == null
        ? db.query(
            "select * from planning_waitlist where status='ACTIVE' order by created_at,id",
            waitMapper)
        : db.query(
            "select * from planning_waitlist where student_id=? order by created_at,id",
            waitMapper,
            student);
  }

  public void insert(WaitEntry w) {
    db.update(
        "insert into planning_waitlist values(?,?,?,?,?,?,?,?,?)",
        w.id(),
        w.studentId(),
        w.lessonTypeId(),
        w.instructorId(),
        w.vehicleId(),
        w.fromTime(),
        w.toTime(),
        w.createdAt(),
        w.status());
  }

  public void waitStatus(UUID id, String status) {
    db.update("update planning_waitlist set status=? where id=?", status, id);
  }

  public Optional<Flash> flash(UUID id, boolean lock) {
    return db
        .query(
            "select * from planning_flash where id=?" + (lock ? " for update" : ""),
            flashMapper,
            id)
        .stream()
        .findFirst();
  }

  public void insert(Flash f) {
    db.update(
        "insert into planning_flash values(?,?,?,?,?,?,?,?,?,?,?)",
        f.id(),
        f.lessonTypeId(),
        f.instructorId(),
        f.vehicleId(),
        f.startTime(),
        f.endTime(),
        f.expiresAt(),
        f.createdAt(),
        f.status(),
        f.lessonId(),
        f.version());
  }

  public void flashStatus(UUID id, String status, UUID lesson) {
    db.update(
        "update planning_flash set status=?,lesson_id=?,version=version+1 where id=?",
        status,
        lesson,
        id);
  }

  public List<Flash> flashes(UUID student, OffsetDateTime now) {
    return db.query(
        "select f.* from planning_flash f join planning_flash_invitations i on i.flash_id=f.id"
            + " where i.student_id=? and f.status='OPEN' and i.opens_at<=? and i.expires_at>? and"
            + " f.expires_at>? order by f.start_time,f.id",
        flashMapper,
        student,
        now,
        now,
        now);
  }

  public void invite(Invitation i) {
    db.update(
        "insert into planning_flash_invitations values(?,?,?,?,?,?)",
        i.flashId(),
        i.waitId(),
        i.studentId(),
        i.rank(),
        i.opensAt(),
        i.expiresAt());
  }

  public List<Invitation> invitations(UUID flash) {
    return db.query(
        "select * from planning_flash_invitations where flash_id=? order by rank",
        (r, n) ->
            new Invitation(
                id(r, "flash_id"),
                id(r, "wait_id"),
                id(r, "student_id"),
                r.getInt("rank"),
                time(r, "opens_at"),
                time(r, "expires_at")),
        flash);
  }

  public Optional<Session> session(UUID id, boolean lock) {
    return db
        .query(
            "select * from practical_sessions where id=?" + (lock ? " for update" : ""),
            sessionMapper,
            id)
        .stream()
        .findFirst();
  }

  public void insert(Session s) {
    db.update(
        "insert into practical_sessions values(?,?,?,?,?,?,?,?,?,?)",
        s.id(),
        s.licenseCategory(),
        s.instructorId(),
        s.vehicleId(),
        s.startTime(),
        s.endTime(),
        s.capacity(),
        s.location(),
        s.status(),
        s.version());
  }

  public void update(Session s) {
    int count =
        db.update(
            "update practical_sessions set"
                + " license_category=?,instructor_id=?,vehicle_id=?,start_time=?,end_time=?,capacity=?,location=?,status=?,version=version+1"
                + " where id=? and version=?",
            s.licenseCategory(),
            s.instructorId(),
            s.vehicleId(),
            s.startTime(),
            s.endTime(),
            s.capacity(),
            s.location(),
            s.status(),
            s.id(),
            s.version());
    if (count != 1)
      throw com.edudrive.booking.domain.model.BookingException.conflict(
          "STALE_VERSION", "Session modifiée : actualiser sa version.");
  }

  public List<Session> sessions(OffsetDateTime start, OffsetDateTime end) {
    return db.query(
        "select * from practical_sessions where start_time<? and end_time>? order by start_time,id",
        sessionMapper,
        end,
        start);
  }

  public Optional<Registration> registration(UUID id) {
    return db
        .query("select * from practical_registrations where id=?", registrationMapper, id)
        .stream()
        .findFirst();
  }

  public List<Registration> registrations(UUID session) {
    return db.query(
        "select * from practical_registrations where session_id=? order by created_at,id",
        registrationMapper,
        session);
  }

  public void insert(Registration r) {
    db.update(
        "insert into practical_registrations values(?,?,?,?,?)",
        r.id(),
        r.sessionId(),
        r.studentId(),
        r.status(),
        r.createdAt());
  }

  public void cancelRegistration(UUID id) {
    db.update("update practical_registrations set status='CANCELLED' where id=?", id);
  }

  public Optional<Receipt> receipt(UUID key) {
    return db
        .query(
            "select * from planning_commands where command_id=?",
            (r, n) ->
                new Receipt(
                    id(r, "actor_id"),
                    r.getString("operation"),
                    r.getString("fingerprint"),
                    id(r, "result_id")),
            key)
        .stream()
        .findFirst();
  }

  public void receipt(UUID key, Receipt r) {
    db.update(
        "insert into planning_commands values(?,?,?,?,?)",
        key,
        r.actorId(),
        r.operation(),
        r.fingerprint(),
        r.resultId());
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void event(Event e) {
    db.update(
        "insert into"
            + " planning_events(id,entity_id,event_type,entity_version,student_id,instructor_id,occurred_at)"
            + " values(?,?,?,?,?,?,?)",
        e.id(),
        e.entityId(),
        e.type(),
        e.version(),
        e.studentId(),
        e.instructorId(),
        e.occurredAt());
    events.publishEvent(e);
  }

  public boolean busy(
      String kind, UUID resource, OffsetDateTime start, OffsetDateTime end, UUID excluded) {
    if (resource == null) return false;
    return Boolean.TRUE.equals(
        db.queryForObject(
            "select exists(select 1 from planning_allocations where resource_kind=? and"
                + " resource_id=? and start_time<? and end_time>? and (?::uuid is null or"
                + " owner_id<>?))",
            Boolean.class,
            kind,
            resource,
            end,
            start,
            excluded,
            excluded));
  }

  public List<Reservation> instructorReservations(
      UUID instructor, OffsetDateTime start, OffsetDateTime end) {
    return db.query(
        "select owner_id,start_time,end_time from planning_allocations where"
            + " resource_kind='INSTRUCTOR' and resource_id=? and start_time<? and end_time>?",
        (r, n) -> new Reservation(id(r, "owner_id"), time(r, "start_time"), time(r, "end_time")),
        instructor,
        end,
        start);
  }

  @Transactional(readOnly = true)
  public List<Event> pending(int limit) {
    if (limit < 1 || limit > 1000)
      throw new IllegalArgumentException("Limite comprise entre 1 et 1000.");
    return db.query(
        "select * from planning_events where delivered_at is null order by occurred_at,id limit ?",
        eventMapper,
        limit);
  }

  @Transactional
  public void acknowledge(UUID event) {
    db.update(
        "update planning_events set delivered_at=current_timestamp where id=? and delivered_at is"
            + " null",
        event);
  }
}
