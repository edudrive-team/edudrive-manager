package com.edudrive.booking;

import static com.edudrive.booking.domain.model.ChangeRequest.Reason.*;
import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import com.edudrive.booking.support.*;
import com.edudrive.booking.support.M2TestProviders.*;
import com.edudrive.planning.application.service.PlanningService;
import com.edudrive.planning.domain.model.InstructorPeriod;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@Import({M2TestProviders.class, com.edudrive.booking.support.TestDatabaseGuard.class})
class BookingTests extends PostgresTestSupport {
  @Autowired BookingService booking;
  @Autowired LessonTypeService types;
  @Autowired PlanningService planning;
  @Autowired LessonRepository lessons;
  @Autowired Identity identity;
  @Autowired Fleet fleet;
  @Autowired Ledger ledger;
  @Autowired MutableClock clock;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager transactions;
  @Autowired LessonEvents events;

  record Fixture(
      UUID admin,
      UUID student,
      UUID instructor,
      UUID vehicle,
      LessonType type,
      OffsetDateTime start) {}

  @BeforeEach
  void setClock() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
  }

  Fixture fixture() {
    var admin = identity.register(Role.ADMIN);
    var student = identity.register(Role.STUDENT);
    var instructor = identity.register(Role.INSTRUCTOR);
    var vehicle = fleet.register();
    ledger.credit(student, 600);
    var type = types.create(admin, "Conduite", "B", 60);
    var start = OffsetDateTime.parse("2030-01-04T10:00:00Z");
    planning.create(
        admin,
        instructor,
        start.minusHours(1),
        start.plusHours(10),
        InstructorPeriod.Kind.AVAILABLE,
        null);
    return new Fixture(admin, student, instructor, vehicle, type, start);
  }

  Lesson reserve(Fixture f) {
    return booking.create(
        f.student(),
        UUID.randomUUID(),
        f.type().getId(),
        f.student(),
        f.start(),
        f.instructor(),
        f.vehicle(),
        true,
        false);
  }

  @Test
  void reservesAndHoldsMinutes() {
    var f = fixture();
    var l = reserve(f);
    assertThat(l.getStatus()).isEqualTo(LessonStatus.CONFIRMED);
    assertThat(ledger.held(f.student())).isEqualTo(60);
    assertThat(ledger.availableMinutes(f.student())).isEqualTo(540);
  }

  @Test
  void requestDoesNotHoldMinutes() {
    var f = fixture();
    var l =
        booking.create(
            f.student(),
            UUID.randomUUID(),
            f.type().getId(),
            f.student(),
            f.start(),
            null,
            null,
            false,
            false);
    assertThat(l.getStatus()).isEqualTo(LessonStatus.REQUESTED);
    assertThat(ledger.held(f.student())).isZero();
  }

  @Test
  void schedulesAndConfirmsARequest() {
    var f = fixture();
    var l =
        booking.create(
            f.student(),
            UUID.randomUUID(),
            f.type().getId(),
            f.student(),
            f.start(),
            null,
            null,
            false,
            false);
    l =
        booking.schedule(
            f.admin(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            f.start(),
            f.instructor(),
            f.vehicle());
    l = booking.confirm(f.student(), UUID.randomUUID(), l.getId(), l.getVersion(), false);
    assertThat(l.getStatus()).isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void refusesNoticeUnder48Hours() {
    var f = fixture();
    assertThatThrownBy(
            () ->
                booking.create(
                    f.student(),
                    UUID.randomUUID(),
                    f.type().getId(),
                    f.student(),
                    OffsetDateTime.now(clock).plusHours(47),
                    f.instructor(),
                    f.vehicle(),
                    true,
                    false))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void acceptsExactly48Hours() {
    var f = fixture();
    var at = OffsetDateTime.now(clock).plusHours(48);
    planning.create(
        f.admin(), f.instructor(), at, at.plusHours(2), InstructorPeriod.Kind.AVAILABLE, null);
    assertThat(
            booking
                .create(
                    f.student(),
                    UUID.randomUUID(),
                    f.type().getId(),
                    f.student(),
                    at,
                    f.instructor(),
                    f.vehicle(),
                    true,
                    false)
                .getStatus())
        .isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void refusesUnavailableInstructor() {
    var f = fixture();
    planning.create(
        f.admin(),
        f.instructor(),
        f.start(),
        f.start().plusHours(1),
        InstructorPeriod.Kind.UNAVAILABLE,
        "Indisponible");
    assertThatThrownBy(() -> reserve(f)).isInstanceOf(BookingException.class);
  }

  @Test
  void refusesIneligibleStudent() {
    var f = fixture();
    identity.disabled.add(f.student());
    assertThatThrownBy(() -> reserve(f)).isInstanceOf(BookingException.class);
    assertThat(ledger.held(f.student())).isZero();
  }

  @Test
  void refusesUnfitVehicle() {
    var f = fixture();
    fleet.blocked.add(f.vehicle());
    assertThatThrownBy(() -> reserve(f)).isInstanceOf(BookingException.class);
  }

  @Test
  void refusesInsufficientBalance() {
    var f = fixture();
    jdbc.update("update m2_test_accounts set minutes=30 where student_id=?", f.student());
    assertThatThrownBy(() -> reserve(f)).isInstanceOf(BookingException.class);
    assertThat(ledger.held(f.student())).isZero();
    assertThat(lessons.search(f.start(), f.start().plusHours(1), f.student(), null, null))
        .isEmpty();
  }

  @Test
  void onlyStaffCanOverrideBalance() {
    var f = fixture();
    jdbc.update("update m2_test_accounts set minutes=30 where student_id=?", f.student());
    assertThatThrownBy(
            () ->
                booking.create(
                    f.student(),
                    UUID.randomUUID(),
                    f.type().getId(),
                    f.student(),
                    f.start(),
                    f.instructor(),
                    f.vehicle(),
                    true,
                    true))
        .isInstanceOf(BookingException.class);
    assertThat(
            booking
                .create(
                    f.admin(),
                    UUID.randomUUID(),
                    f.type().getId(),
                    f.student(),
                    f.start(),
                    f.instructor(),
                    f.vehicle(),
                    true,
                    true)
                .getStatus())
        .isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void rollsBackLessonAndHoldTogether() {
    var f = fixture();
    ledger.failAfterHold.add(f.student());
    assertThatThrownBy(() -> reserve(f)).isInstanceOf(BookingException.class);
    assertThat(ledger.held(f.student())).isZero();
    assertThat(ledger.availableMinutes(f.student())).isEqualTo(600);
    assertThat(lessons.search(f.start(), f.start().plusHours(1), f.student(), null, null))
        .isEmpty();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from booking_commands where actor_id=?",
                Integer.class,
                f.student()))
        .isZero();
  }

  @Test
  void replaysBookingWithoutAnotherHold() {
    var f = fixture();
    var cmd = UUID.randomUUID();
    var a =
        booking.create(
            f.student(),
            cmd,
            f.type().getId(),
            f.student(),
            f.start(),
            f.instructor(),
            f.vehicle(),
            true,
            false);
    var b =
        booking.create(
            f.student(),
            cmd,
            f.type().getId(),
            f.student(),
            f.start(),
            f.instructor(),
            f.vehicle(),
            true,
            false);
    assertThat(a.getId()).isEqualTo(b.getId());
    assertThat(ledger.held(f.student())).isEqualTo(60);
  }

  @Test
  void refusesChangedContentForSameCommand() {
    var f = fixture();
    var cmd = UUID.randomUUID();
    booking.create(
        f.student(),
        cmd,
        f.type().getId(),
        f.student(),
        f.start(),
        f.instructor(),
        f.vehicle(),
        true,
        false);
    assertThatThrownBy(
            () ->
                booking.create(
                    f.student(),
                    cmd,
                    f.type().getId(),
                    f.student(),
                    f.start().plusHours(2),
                    f.instructor(),
                    f.vehicle(),
                    true,
                    false))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void startsCompletesAndBillsActualDurationOnce() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().toInstant());
    l = booking.start(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion());
    clock.set(f.start().plusMinutes(50).plusSeconds(1).toInstant());
    var cmd = UUID.randomUUID();
    var done = booking.complete(f.instructor(), cmd, l.getId(), l.getVersion(), false);
    booking.complete(f.instructor(), cmd, l.getId(), l.getVersion(), false);
    assertThat(done.getStatus()).isEqualTo(LessonStatus.COMPLETED);
    assertThat(ledger.billed(f.student())).isEqualTo(51);
    assertThat(ledger.held(f.student())).isZero();
    assertThat(done.getActualEndTime().toInstant()).isEqualTo(clock.instant());
  }

  @Test
  void refusesStartingBeforePlannedTime() {
    var f = fixture();
    var l = reserve(f);
    assertThatThrownBy(
            () -> booking.start(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion()))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void refusesStoppingAnUnstartedLesson() {
    var f = fixture();
    var l = reserve(f);
    assertThatThrownBy(
            () ->
                booking.complete(
                    f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion(), false))
        .isInstanceOf(BookingException.class);
    assertThat(ledger.billed(f.student())).isZero();
  }

  @Test
  void refusesStaleVersions() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().toInstant());
    assertThatThrownBy(
            () -> booking.start(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion() - 1))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void cancelsFreeAtExactly24Hours() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().minusHours(24).toInstant());
    assertThat(
            booking
                .cancel(f.student(), UUID.randomUUID(), l.getId(), l.getVersion(), PERSONAL)
                .getStatus())
        .isEqualTo(LessonStatus.CANCELLED);
    assertThat(ledger.held(f.student())).isZero();
    assertThat(ledger.billed(f.student())).isZero();
  }

  @Test
  void requiresArbitrationForLateCancellation() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().minusHours(23).toInstant());
    assertThatThrownBy(
            () ->
                booking.cancel(f.student(), UUID.randomUUID(), l.getId(), l.getVersion(), PERSONAL))
        .isInstanceOf(BookingException.class);
    assertThat(ledger.held(f.student())).isEqualTo(60);
  }

  @Test
  void approvedLateCancellationBillsOnce() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().minusHours(23).toInstant());
    var r =
        booking.requestChange(
            f.student(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            ChangeRequest.Action.CANCEL,
            null,
            null,
            null,
            PERSONAL,
            "Annulation tardive");
    var cmd = UUID.randomUUID();
    booking.decideChange(f.admin(), cmd, r.id(), true, "Accord");
    booking.decideChange(f.admin(), cmd, r.id(), true, "Accord");
    assertThat(ledger.billed(f.student())).isEqualTo(60);
    assertThat(ledger.held(f.student())).isZero();
  }

  @ParameterizedTest
  @ValueSource(strings = {"WEATHER", "SCHOOL_BREAKDOWN"})
  void approvedExemptionsReleaseHours(String reason) {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().minusHours(2).toInstant());
    var r =
        booking.requestChange(
            f.student(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            ChangeRequest.Action.CANCEL,
            null,
            null,
            null,
            ChangeRequest.Reason.valueOf(reason),
            "Motif à vérifier");
    booking.decideChange(f.admin(), UUID.randomUUID(), r.id(), true, "Motif validé");
    assertThat(ledger.billed(f.student())).isZero();
    assertThat(ledger.held(f.student())).isZero();
  }

  @Test
  void studentCannotSelfGrantExemption() {
    var f = fixture();
    var l = reserve(f);
    assertThatThrownBy(
            () ->
                booking.cancel(f.student(), UUID.randomUUID(), l.getId(), l.getVersion(), WEATHER))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void refusalKeepsOriginalLesson() {
    var f = fixture();
    var l = reserve(f);
    var r =
        booking.requestChange(
            f.student(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            ChangeRequest.Action.CANCEL,
            null,
            null,
            null,
            PERSONAL,
            "Demande");
    booking.decideChange(f.admin(), UUID.randomUUID(), r.id(), false, "Refus motivé");
    assertThat(booking.find(f.student(), l.getId()).getStatus()).isEqualTo(LessonStatus.CONFIRMED);
    assertThat(ledger.held(f.student())).isEqualTo(60);
  }

  @Test
  void reportsToNewAvailableTimeWithoutNewHold() {
    var f = fixture();
    var l = reserve(f);
    var next = f.start().plusHours(2);
    var changed =
        booking.reschedule(
            f.student(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            next,
            f.instructor(),
            f.vehicle());
    assertThat(changed.getStartTime().toInstant()).isEqualTo(next.toInstant());
    assertThat(ledger.held(f.student())).isEqualTo(60);
  }

  @Test
  void failedReportPreservesOriginalTimeAndHold() {
    var f = fixture();
    var l = reserve(f);
    var next = f.start().plusDays(5);
    assertThatThrownBy(
            () ->
                booking.reschedule(
                    f.student(),
                    UUID.randomUUID(),
                    l.getId(),
                    l.getVersion(),
                    next,
                    f.instructor(),
                    f.vehicle()))
        .isInstanceOf(BookingException.class);
    assertThat(booking.find(f.student(), l.getId()).getStartTime().toInstant())
        .isEqualTo(f.start().toInstant());
    assertThat(ledger.held(f.student())).isEqualTo(60);
  }

  @Test
  void reassignsToAnotherQualifiedInstructorAndVehicle() {
    var f = fixture();
    var l = reserve(f);
    var instructor = identity.register(Role.INSTRUCTOR);
    var vehicle = fleet.register();
    planning.create(
        f.admin(),
        instructor,
        f.start(),
        f.start().plusHours(2),
        InstructorPeriod.Kind.AVAILABLE,
        null);
    var changed =
        booking.reschedule(
            f.admin(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            f.start(),
            instructor,
            vehicle);
    assertThat(changed.getInstructorId()).isEqualTo(instructor);
    assertThat(changed.getVehicleId()).isEqualTo(vehicle);
  }

  @Test
  void unexcusedAbsenceBillsPlannedDuration() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().toInstant());
    booking.absent(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion(), false);
    assertThat(ledger.billed(f.student())).isEqualTo(60);
  }

  @Test
  void justifiedAbsenceRequiresStaffAndReleasesHold() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().toInstant());
    assertThatThrownBy(
            () ->
                booking.absent(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion(), true))
        .isInstanceOf(BookingException.class);
    booking.absent(f.admin(), UUID.randomUUID(), l.getId(), l.getVersion(), true);
    assertThat(ledger.billed(f.student())).isZero();
    assertThat(ledger.held(f.student())).isZero();
  }

  @Test
  void refusesAbsenceBeforeLesson() {
    var f = fixture();
    var l = reserve(f);
    assertThatThrownBy(
            () ->
                booking.absent(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion(), false))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void protectsAnotherStudentsLesson() {
    var f = fixture();
    var l = reserve(f);
    var stranger = identity.register(Role.STUDENT);
    assertThatThrownBy(() -> booking.find(stranger, l.getId()))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void outboxRecordsConfirmedFacts() {
    var f = fixture();
    var l = reserve(f);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from booking_events where lesson_id=? and"
                    + " event_type='LessonConfirmed' and delivered_at is null",
                Integer.class,
                l.getId()))
        .isEqualTo(1);
    assertThat(events.pendingEvents(1)).isNotEmpty();
    var id =
        jdbc.queryForObject(
            "select id from booking_events where lesson_id=? and event_type='LessonConfirmed'",
            UUID.class,
            l.getId());
    events.acknowledge(id);
    events.acknowledge(id);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from booking_events where id=? and delivered_at is not null",
                Integer.class,
                id))
        .isEqualTo(1);
  }

  @Test
  void cancelledLessonsReleaseResourceSlot() {
    var f = fixture();
    var l = reserve(f);
    booking.cancel(f.student(), UUID.randomUUID(), l.getId(), l.getVersion(), PERSONAL);
    assertThat(reserve(f).getStatus()).isEqualTo(LessonStatus.CONFIRMED);
  }

  @ParameterizedTest
  @ValueSource(strings = {"student", "instructor", "vehicle"})
  void concurrentBookingsHaveOneWinner(String resource) throws Exception {
    var a = fixture();
    var b = fixture();
    var student = resource.equals("student") ? a.student() : b.student();
    var instructor = resource.equals("instructor") ? a.instructor() : b.instructor();
    var vehicle = resource.equals("vehicle") ? a.vehicle() : b.vehicle();
    runCompeting(
        () -> reserve(a),
        () ->
            booking.create(
                student,
                UUID.randomUUID(),
                b.type().getId(),
                student,
                b.start(),
                instructor,
                vehicle,
                true,
                false));
    assertThat(ledger.held(a.student()) + ledger.held(b.student())).isEqualTo(60);
  }

  @ParameterizedTest
  @ValueSource(strings = {"student", "instructor", "vehicle"})
  void postgresExclusionsProtectEvenDirectConcurrentWrites(String resource) throws Exception {
    var a = fixture();
    var b = fixture();
    var student = resource.equals("student") ? a.student() : b.student();
    var instructor = resource.equals("instructor") ? a.instructor() : b.instructor();
    var vehicle = resource.equals("vehicle") ? a.vehicle() : b.vehicle();
    runCompeting(
        () ->
            new TransactionTemplate(transactions)
                .execute(
                    s ->
                        lessons.save(
                            new Lesson(
                                UUID.randomUUID(),
                                a.type(),
                                a.start(),
                                a.start().plusHours(1),
                                LessonStatus.SCHEDULED,
                                a.student(),
                                a.instructor(),
                                a.vehicle()))),
        () ->
            new TransactionTemplate(transactions)
                .execute(
                    s ->
                        lessons.save(
                            new Lesson(
                                UUID.randomUUID(),
                                b.type(),
                                b.start(),
                                b.start().plusHours(1),
                                LessonStatus.SCHEDULED,
                                student,
                                instructor,
                                vehicle))));
  }

  @Test
  void adjacentLessonsAreAllowed() {
    var f = fixture();
    reserve(f);
    assertThat(
            booking
                .create(
                    f.student(),
                    UUID.randomUUID(),
                    f.type().getId(),
                    f.student(),
                    f.start().plusHours(1),
                    f.instructor(),
                    f.vehicle(),
                    true,
                    false)
                .getStatus())
        .isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void simultaneousIdenticalCommandHoldsOnlyOnce() throws Exception {
    var f = fixture();
    var cmd = UUID.randomUUID();
    var executor = Executors.newFixedThreadPool(2);
    var ready = new CountDownLatch(2);
    var go = new CountDownLatch(1);
    try {
      var work =
          (Callable<Lesson>)
              () -> {
                ready.countDown();
                go.await(10, TimeUnit.SECONDS);
                return booking.create(
                    f.student(),
                    cmd,
                    f.type().getId(),
                    f.student(),
                    f.start(),
                    f.instructor(),
                    f.vehicle(),
                    true,
                    false);
              };
      var a = executor.submit(work);
      var b = executor.submit(work);
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      go.countDown();
      assertThat(a.get(20, TimeUnit.SECONDS).getId())
          .isEqualTo(b.get(20, TimeUnit.SECONDS).getId());
      assertThat(ledger.held(f.student())).isEqualTo(60);
    } finally {
      executor.shutdownNow();
    }
  }

  private void runCompeting(Callable<?> a, Callable<?> b) throws Exception {
    var executor = Executors.newFixedThreadPool(2);
    var ready = new CountDownLatch(2);
    var go = new CountDownLatch(1);
    java.util.function.Function<Callable<?>, Callable<Boolean>> task =
        work ->
            () -> {
              ready.countDown();
              if (!go.await(10, TimeUnit.SECONDS)) throw new AssertionError("Barrière expirée.");
              try {
                work.call();
                return true;
              } catch (BookingException
                  | org.springframework.dao.DataIntegrityViolationException ex) {
                return false;
              }
            };
    try {
      var first = executor.submit(task.apply(a));
      var second = executor.submit(task.apply(b));
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      go.countDown();
      int winners =
          (first.get(20, TimeUnit.SECONDS) ? 1 : 0) + (second.get(20, TimeUnit.SECONDS) ? 1 : 0);
      assertThat(winners).isEqualTo(1);
    } finally {
      executor.shutdownNow();
    }
  }

  @Test
  void failedCompletionKeepsStateAndHold() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().toInstant());
    l = booking.start(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion());
    clock.set(f.start().plusMinutes(601).toInstant());
    final Lesson running = l;
    assertThatThrownBy(
            () ->
                booking.complete(
                    f.instructor(),
                    UUID.randomUUID(),
                    running.getId(),
                    running.getVersion(),
                    false))
        .isInstanceOf(BookingException.class);
    var read = booking.find(f.instructor(), l.getId());
    assertThat(read.getStatus()).isEqualTo(LessonStatus.IN_PROGRESS);
    assertThat(read.getActualEndTime()).isNull();
    assertThat(ledger.held(f.student())).isEqualTo(60);
    assertThat(ledger.billed(f.student())).isZero();
  }

  @Test
  void preventsStartingNextLessonWhilePreviousIsStillRunning() {
    var f = fixture();
    var first = reserve(f);
    var second =
        booking.create(
            f.student(),
            UUID.randomUUID(),
            f.type().getId(),
            f.student(),
            f.start().plusHours(1),
            f.instructor(),
            f.vehicle(),
            true,
            false);
    clock.set(f.start().toInstant());
    booking.start(f.instructor(), UUID.randomUUID(), first.getId(), first.getVersion());
    clock.set(f.start().plusHours(1).toInstant());
    assertThatThrownBy(
            () ->
                booking.start(
                    f.instructor(), UUID.randomUUID(), second.getId(), second.getVersion()))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void approvesShortNoticeReportWithoutDuplicatingHold() {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().minusHours(2).toInstant());
    var r =
        booking.requestChange(
            f.student(),
            UUID.randomUUID(),
            l.getId(),
            l.getVersion(),
            ChangeRequest.Action.RESCHEDULE,
            f.start().plusHours(1),
            f.instructor(),
            f.vehicle(),
            PERSONAL,
            "Report urgent");
    booking.decideChange(f.admin(), UUID.randomUUID(), r.id(), true, "Report accepté");
    assertThat(booking.find(f.student(), l.getId()).getStartTime().toInstant())
        .isEqualTo(f.start().plusHours(1).toInstant());
    assertThat(ledger.held(f.student())).isEqualTo(60);
  }

  @Test
  void incomingVehicleEventIsIdempotentAndDoesNotCancelLessons() {
    var f = fixture();
    var l = reserve(f);
    var event = UUID.randomUUID();
    assertThat(booking.vehicleUnavailable(event, f.vehicle(), f.start(), f.start().plusDays(1)))
        .hasSize(1);
    booking.vehicleUnavailable(event, f.vehicle(), f.start(), f.start().plusDays(1));
    assertThat(
            jdbc.queryForObject(
                "select count(*) from booking_events where lesson_id=? and"
                    + " event_type='VehicleUnavailableAffectsLesson'",
                Integer.class,
                l.getId()))
        .isEqualTo(1);
    assertThat(booking.find(f.student(), l.getId()).getStatus()).isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void authorizedOverdraftCoversTheApprovedPlannedSettlement() {
    var f = fixture();
    jdbc.update("update m2_test_accounts set minutes=30 where student_id=?", f.student());
    var l =
        booking.create(
            f.admin(),
            UUID.randomUUID(),
            f.type().getId(),
            f.student(),
            f.start(),
            f.instructor(),
            f.vehicle(),
            true,
            true);
    clock.set(f.start().toInstant());
    booking.absent(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion(), false);
    assertThat(ledger.billed(f.student())).isEqualTo(60);
    assertThat(ledger.availableMinutes(f.student())).isEqualTo(-30);
  }

  @Test
  void concurrentLeaveApprovalAndBookingHaveOneWinner() throws Exception {
    var f = fixture();
    var leave =
        planning.create(
            f.instructor(),
            f.instructor(),
            f.start(),
            f.start().plusHours(1),
            InstructorPeriod.Kind.LEAVE,
            "Congé");
    runCompeting(() -> reserve(f), () -> planning.decideLeave(f.admin(), leave.id(), true));
    boolean approved = planning.require(leave.id()).status() == InstructorPeriod.Status.APPROVED;
    assertThat(ledger.held(f.student())).isEqualTo(approved ? 0 : 60);
  }

  @Test
  void concurrentCompletionsDoNotDoubleBill() throws Exception {
    var f = fixture();
    var l = reserve(f);
    clock.set(f.start().toInstant());
    var running = booking.start(f.instructor(), UUID.randomUUID(), l.getId(), l.getVersion());
    clock.set(f.start().plusMinutes(30).toInstant());
    runCompeting(
        () ->
            booking.complete(
                f.instructor(), UUID.randomUUID(), running.getId(), running.getVersion(), false),
        () ->
            booking.complete(
                f.instructor(), UUID.randomUUID(), running.getId(), running.getVersion(), false));
    assertThat(ledger.billed(f.student())).isEqualTo(30);
    assertThat(ledger.held(f.student())).isZero();
  }

  @Test
  void concurrentAdjacentBookingsCannotOverspendSamePackage() throws Exception {
    var f = fixture();
    jdbc.update("update m2_test_accounts set minutes=60 where student_id=?", f.student());
    runCompeting(
        () -> reserve(f),
        () ->
            booking.create(
                f.student(),
                UUID.randomUUID(),
                f.type().getId(),
                f.student(),
                f.start().plusHours(1),
                f.instructor(),
                f.vehicle(),
                true,
                false));
    assertThat(ledger.held(f.student())).isEqualTo(60);
    assertThat(ledger.availableMinutes(f.student())).isZero();
  }

  @Test
  void reportIntoOccupiedVehicleKeepsOldReservation() {
    var a = fixture();
    var b = fixture();
    var old = reserve(a);
    booking.create(
        b.student(),
        UUID.randomUUID(),
        b.type().getId(),
        b.student(),
        b.start().plusHours(2),
        b.instructor(),
        b.vehicle(),
        true,
        false);
    assertThatThrownBy(
            () ->
                booking.reschedule(
                    a.student(),
                    UUID.randomUUID(),
                    old.getId(),
                    old.getVersion(),
                    a.start().plusHours(2),
                    a.instructor(),
                    b.vehicle()))
        .isInstanceOf(BookingException.class);
    var read = booking.find(a.student(), old.getId());
    assertThat(read.getVehicleId()).isEqualTo(a.vehicle());
    assertThat(read.getStartTime().toInstant()).isEqualTo(a.start().toInstant());
    assertThat(ledger.held(a.student())).isEqualTo(60);
  }
}
