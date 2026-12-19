package com.edudrive.booking.support;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;

@TestConfiguration(proxyBeanMethods = false)
public class M2TestProviders {
  public enum Role {
    STUDENT,
    INSTRUCTOR,
    SECRETARY,
    ADMIN
  }

  public static final class MutableClock extends Clock {
    private final AtomicReference<Instant> now =
        new AtomicReference<>(Instant.parse("2030-01-01T00:00:00Z"));

    public void set(Instant value) {
      now.set(value);
    }

    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    public Clock withZone(ZoneId zone) {
      return this;
    }

    public Instant instant() {
      return now.get();
    }
  }

  public static final class Identity implements StudentAccess {
    private final Map<UUID, Role> users = new ConcurrentHashMap<>();
    public final Set<UUID> disabled = ConcurrentHashMap.newKeySet();

    public UUID register(Role role) {
      UUID id = UUID.randomUUID();
      users.put(id, role);
      return id;
    }

    public void revoke(UUID id) {
      users.remove(id);
    }

    public UUID resolveActor(String name) {
      var id = UUID.fromString(name);
      if (!users.containsKey(id)) deny();
      return id;
    }

    private void deny() {
      throw new BookingException(
          BookingException.Kind.FORBIDDEN, "ACCESS_DENIED", "Accès refusé par M1 de test.");
    }

    public void requirePermission(
        UUID actor, Permission permission, UUID student, UUID instructor) {
      Role role = users.get(actor);
      if (role == null) deny();
      boolean staff = role == Role.ADMIN || role == Role.SECRETARY;
      boolean ownStudent = role == Role.STUDENT && actor.equals(student),
          ownInstructor = role == Role.INSTRUCTOR && actor.equals(instructor);
      boolean allowed =
          switch (permission) {
            case VIEW_TYPES -> true;
            case MANAGE_TYPES,
                    SCHEDULE_LESSON,
                    ARBITRATE,
                    OVERRIDE_BALANCE,
                    APPROVE_LEAVE,
                    VIEW_GLOBAL_CALENDAR ->
                staff;
            case REQUEST_LESSON, CONFIRM_LESSON, CANCEL_LESSON, RESCHEDULE_LESSON ->
                staff || ownStudent;
            case RUN_LESSON, DECLARE_ABSENCE -> staff || ownInstructor;
            case MANAGE_AVAILABILITY, REQUEST_LEAVE -> staff || ownInstructor;
            case VIEW_LESSON, VIEW_CALENDAR -> staff || ownStudent || ownInstructor;
          };
      if (!allowed) deny();
    }

    public void requireEligibleStudent(UUID actor, UUID student, String category) {
      if (users.get(student) != Role.STUDENT || disabled.contains(student) || !"B".equals(category))
        deny();
    }

    public void requireQualifiedInstructor(UUID actor, UUID instructor, String category) {
      if (users.get(instructor) != Role.INSTRUCTOR || (category != null && !"B".equals(category)))
        deny();
    }
  }

  public static final class Fleet implements FleetEligibility {
    public final Set<UUID> vehicles = ConcurrentHashMap.newKeySet(),
        blocked = ConcurrentHashMap.newKeySet();

    public UUID register() {
      var id = UUID.randomUUID();
      vehicles.add(id);
      return id;
    }

    public void requireEligible(
        UUID vehicle, String category, OffsetDateTime start, OffsetDateTime end) {
      if (!vehicles.contains(vehicle) || blocked.contains(vehicle) || !"B".equals(category))
        throw BookingException.conflict("VEHICLE_UNAVAILABLE", "Véhicule non admissible.");
    }
  }

  /**
   * Substitut SQL uniquement dans edudrive_test : ses écritures participent aux transactions M2.
   */
  public static final class Ledger implements PackageLedger {
    private final JdbcTemplate jdbc;
    public final Set<UUID> failAfterHold = ConcurrentHashMap.newKeySet();

    public Ledger(JdbcTemplate jdbc) {
      this.jdbc = jdbc;
      if (!jdbc.queryForObject("select current_database()", String.class).endsWith("_test"))
        throw new IllegalStateException("Fixtures réservées à une base de test.");
      jdbc.execute(
          "create table if not exists m2_test_accounts(student_id uuid primary key,minutes integer"
              + " not null)");
      jdbc.execute(
          "create table if not exists m2_test_holds(lesson_id uuid primary key,student_id uuid not"
              + " null,minutes integer not null)");
      jdbc.execute(
          "alter table m2_test_holds add column if not exists authorized_overdraft boolean not null"
              + " default false");
      jdbc.execute(
          "create table if not exists m2_test_settlements(lesson_id uuid primary key,student_id"
              + " uuid not null,minutes integer not null)");
    }

    public void credit(UUID student, int minutes) {
      jdbc.update("insert into m2_test_accounts values(?,?)", student, minutes);
    }

    public int availableMinutes(UUID student) {
      return jdbc.queryForObject(
          "select minutes-coalesce((select sum(h.minutes) from m2_test_holds h where"
              + " h.student_id=a.student_id),0) from m2_test_accounts a where student_id=?",
          Integer.class,
          student);
    }

    private int lockBalance(UUID student) {
      return jdbc.queryForObject(
          "select minutes from m2_test_accounts where student_id=? for update",
          Integer.class,
          student);
    }

    public void hold(UUID lesson, UUID student, int minutes, UUID command, boolean override) {
      lockBalance(student);
      if (!override && availableMinutes(student) < minutes)
        throw new BookingException(
            BookingException.Kind.INSUFFICIENT_BALANCE,
            "INSUFFICIENT_MINUTES",
            "Solde insuffisant.");
      jdbc.update(
          "insert into m2_test_holds(lesson_id,student_id,minutes,authorized_overdraft)"
              + " values(?,?,?,?)",
          lesson,
          student,
          minutes,
          override);
      if (failAfterHold.contains(student))
        throw BookingException.invalid("Échec simulé après retenue.");
    }

    public void release(UUID lesson, UUID student, UUID command) {
      lockBalance(student);
      jdbc.update("delete from m2_test_holds where lesson_id=?", lesson);
    }

    public void settle(UUID lesson, UUID student, int minutes, UUID command, boolean override) {
      lockBalance(student);
      if (jdbc.queryForObject(
              "select count(*) from m2_test_settlements where lesson_id=?", Integer.class, lesson)
          > 0) return;
      int own =
          jdbc.queryForObject(
              "select coalesce(sum(minutes),0) from m2_test_holds where lesson_id=?",
              Integer.class,
              lesson);
      boolean coveredByApproval =
          Boolean.TRUE.equals(
                  jdbc.queryForObject(
                      "select coalesce(bool_or(authorized_overdraft),false) from m2_test_holds"
                          + " where lesson_id=?",
                      Boolean.class,
                      lesson))
              && minutes <= own;
      if (!override && !coveredByApproval && availableMinutes(student) + own < minutes)
        throw new BookingException(
            BookingException.Kind.INSUFFICIENT_BALANCE,
            "INSUFFICIENT_MINUTES",
            "Solde insuffisant.");
      jdbc.update("delete from m2_test_holds where lesson_id=?", lesson);
      jdbc.update(
          "update m2_test_accounts set minutes=minutes-? where student_id=?", minutes, student);
      jdbc.update("insert into m2_test_settlements values(?,?,?)", lesson, student, minutes);
    }

    public int held(UUID student) {
      return jdbc.queryForObject(
          "select coalesce(sum(minutes),0) from m2_test_holds where student_id=?",
          Integer.class,
          student);
    }

    public int billed(UUID student) {
      return jdbc.queryForObject(
          "select coalesce(sum(minutes),0) from m2_test_settlements where student_id=?",
          Integer.class,
          student);
    }
  }

  @Bean
  @Primary
  MutableClock testClock() {
    return new MutableClock();
  }

  @Bean
  @Primary
  Identity testIdentity() {
    return new Identity();
  }

  @Bean
  @Primary
  Fleet testFleet() {
    return new Fleet();
  }

  @Bean
  @Primary
  @DependsOn("flywayInitializer")
  Ledger testLedger(JdbcTemplate jdbc) {
    return new Ledger(jdbc);
  }
}
