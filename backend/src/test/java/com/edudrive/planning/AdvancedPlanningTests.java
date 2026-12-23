package com.edudrive.planning;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import com.edudrive.booking.support.*;
import com.edudrive.booking.support.M2TestProviders.*;
import com.edudrive.planning.application.service.*;
import com.edudrive.planning.application.service.PracticalSessionService.SessionInput;
import com.edudrive.planning.application.service.WaitlistService.*;
import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import com.edudrive.planning.domain.model.InstructorPeriod;
import com.edudrive.planning.domain.port.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
      "edudrive.planning.flash-cohort-size=1"
    })
@AutoConfigureMockMvc
@Import({M2TestProviders.class, TestDatabaseGuard.class, AdvancedTestProviders.class})
class AdvancedPlanningTests extends PostgresTestSupport {
  @Autowired Identity identity;
  @Autowired Fleet fleet;
  @Autowired Ledger ledger;
  @Autowired MutableClock clock;
  @Autowired AdvancedTestProviders.Readiness readiness;
  @Autowired AdvancedTestProviders.Preferences preferences;
  @Autowired FlashReleaseProcessor releaseProcessor;
  @Autowired LessonTypeService types;
  @Autowired BookingService booking;
  @Autowired PlanningService planning;
  @Autowired WaitlistService waitlist;
  @Autowired RecommendationService recommendations;
  @Autowired PracticalSessionService exams;
  @Autowired AdvancedPlanningRepository repository;
  @Autowired PlanningAllocations allocations;
  @Autowired PracticalExamSchedule examSchedule;
  @Autowired PlanningNotifications notifications;
  @Autowired PlanningFacts facts;
  @Autowired JdbcTemplate db;
  @Autowired PlatformTransactionManager manager;
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  UUID admin, student, instructor, vehicle;
  LessonType type;
  final OffsetDateTime start = OffsetDateTime.parse("2030-01-04T10:00:00Z");
  final OffsetDateTime flashStart = OffsetDateTime.parse("2030-01-02T10:00:00Z");

  @BeforeEach
  void prepare() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
    admin = identity.register(Role.ADMIN);
    student = newStudent();
    instructor = identity.register(Role.INSTRUCTOR);
    vehicle = fleet.register();
    type = types.create(admin, "Ville", "B", 60);
    planning.create(
        admin,
        instructor,
        flashStart.minusHours(2),
        start.plusHours(10),
        InstructorPeriod.Kind.AVAILABLE,
        null);
  }

  UUID newStudent() {
    UUID s = identity.register(Role.STUDENT);
    ledger.credit(s, 600);
    return s;
  }

  UUID key() {
    return UUID.randomUUID();
  }

  SessionInput sessionInput(UUID i, UUID v, OffsetDateTime time, int capacity) {
    return new SessionInput("B", i, v, time, time.plusHours(2), capacity, "Centre Casablanca");
  }

  Session session(int capacity) {
    return exams.create(admin, key(), sessionInput(instructor, vehicle, start, capacity));
  }

  WaitEntry join(UUID s) {
    return waitlist.join(
        s,
        key(),
        new WaitInput(
            s,
            type.getId(),
            instructor,
            vehicle,
            flashStart.minusHours(1),
            flashStart.plusHours(2)));
  }

  Flash offer() {
    return waitlist.publish(
        admin, key(), new FlashInput(type.getId(), instructor, vehicle, flashStart));
  }

  Lesson reserve(UUID s, UUID i, UUID v, OffsetDateTime time) {
    return booking.create(s, key(), type.getId(), s, time, i, v, true, false);
  }

  void conflict(Runnable action, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            BookingException.class, e -> assertThat(e.getCode()).isEqualTo(code));
  }

  Lesson cancelLate(Lesson lesson) {
    var request =
        booking.requestChange(
            admin,
            key(),
            lesson.getId(),
            lesson.getVersion(),
            ChangeRequest.Action.CANCEL,
            null,
            null,
            null,
            ChangeRequest.Reason.SCHOOL_BREAKDOWN,
            "Annulation validée par le secrétaire");
    booking.decideChange(
        admin, key(), request.id(), true, "Créneau à proposer aux élèves en attente");
    return booking.find(admin, lesson.getId());
  }

  List<Object> race(Supplier<?> first, Supplier<?> second) throws Exception {
    var pool = Executors.newFixedThreadPool(2);
    var gate = new CountDownLatch(1);
    try {
      List<Future<Object>> jobs = new ArrayList<>();
      for (var action : List.of(first, second))
        jobs.add(
            pool.submit(
                () -> {
                  gate.await();
                  try {
                    return action.get();
                  } catch (Exception e) {
                    return e;
                  }
                }));
      gate.countDown();
      List<Object> values = new ArrayList<>();
      for (var job : jobs) values.add(job.get(15, TimeUnit.SECONDS));
      return values;
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void waitlistJoinIsIdempotent() {
    UUID key = key();
    var input =
        new WaitInput(student, type.getId(), null, null, flashStart, flashStart.plusHours(2));
    var first = waitlist.join(student, key, input);
    assertThat(waitlist.join(student, key, input).id()).isEqualTo(first.id());
    assertThat(waitlist.list(student, student)).hasSize(1);
  }

  @Test
  void waitlistRejectsDuplicateActiveEntry() {
    join(student);
    assertThatThrownBy(() -> join(student)).isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void waitlistRejectsChangedIdempotencyPayload() {
    UUID k = key();
    waitlist.join(
        student,
        k,
        new WaitInput(student, type.getId(), null, null, flashStart, flashStart.plusHours(2)));
    conflict(
        () ->
            waitlist.join(
                student,
                k,
                new WaitInput(
                    student, type.getId(), instructor, null, flashStart, flashStart.plusHours(2))),
        "IDEMPOTENCY_CONFLICT");
  }

  @Test
  void waitlistIsPrivate() {
    join(student);
    assertThatThrownBy(() -> waitlist.list(newStudent(), student))
        .isInstanceOf(BookingException.class);
    assertThatThrownBy(() -> waitlist.list(student, null)).isInstanceOf(BookingException.class);
  }

  @Test
  void waitlistCancellationCanBeReplayed() {
    var w = join(student);
    UUID k = key();
    assertThat(waitlist.cancel(student, k, w.id()).status()).isEqualTo("CANCELLED");
    assertThat(waitlist.cancel(student, k, w.id()).status()).isEqualTo("CANCELLED");
    assertThat(ledger.held(student)).isZero();
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 32})
  void waitlistRejectsInvalidWindow(int days) {
    assertThatThrownBy(
            () ->
                waitlist.join(
                    student,
                    key(),
                    new WaitInput(
                        student, type.getId(), null, null, flashStart, flashStart.plusDays(days))))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void flashRanksUrgentExamBeforeOlderEntry() {
    join(student);
    clock.set(Instant.parse("2030-01-01T00:01:00Z"));
    UUID urgent = newStudent();
    join(urgent);
    readiness.assessments.put(
        urgent, new ExamReadiness.Assessment(true, LocalDate.parse("2030-01-06")));
    var f = offer();
    assertThat(repository.invitations(f.id()))
        .extracting(Invitation::studentId)
        .containsExactly(urgent, student);
    assertThat(waitlist.offers(student, student)).isEmpty();
    assertThat(waitlist.offers(urgent, urgent)).hasSize(1);
  }

  @Test
  void flashPreservesFifoWhenNoUrgency() {
    join(student);
    clock.set(Instant.parse("2030-01-01T00:01:00Z"));
    UUID later = newStudent();
    join(later);
    assertThat(repository.invitations(offer().id()))
        .extracting(Invitation::studentId)
        .containsExactly(student, later);
  }

  @Test
  void flashSkipsIneligibleCandidates() {
    join(student);
    identity.disabled.add(student);
    UUID eligible = newStudent();
    join(eligible);
    assertThat(repository.invitations(offer().id()))
        .extracting(Invitation::studentId)
        .containsExactly(eligible);
  }

  @Test
  void flashRequiresAtLeastOneCandidate() {
    conflict(this::offer, "NO_CANDIDATE");
  }

  @Test
  void flashPublishingIsIdempotent() {
    join(student);
    UUID k = key();
    var input = new FlashInput(type.getId(), instructor, vehicle, flashStart);
    assertThat(waitlist.publish(admin, k, input).id())
        .isEqualTo(waitlist.publish(admin, k, input).id());
  }

  @Test
  void flashCannotBypassNormalNoticeWithoutConsent() {
    join(student);
    var f = offer();
    assertThatThrownBy(() -> booking.claimFlash(student, key(), f.id(), student, false))
        .isInstanceOf(BookingException.class);
    assertThat(ledger.held(student)).isZero();
  }

  @Test
  void normalBookingStillRejectsShortNotice() {
    assertThatThrownBy(() -> reserve(student, instructor, vehicle, flashStart))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void flashClaimsAndHoldsOnce() {
    var entry = join(student);
    var f = offer();
    UUID k = key();
    var lesson = booking.claimFlash(student, k, f.id(), student, true);
    assertThat(lesson.getStatus()).isEqualTo(LessonStatus.CONFIRMED);
    assertThat(ledger.held(student)).isEqualTo(60);
    assertThat(repository.waitEntry(entry.id()).orElseThrow().status()).isEqualTo("FULFILLED");
    clock.set(f.expiresAt().plusHours(1).toInstant());
    assertThat(booking.claimFlash(student, k, f.id(), student, true).getId())
        .isEqualTo(lesson.getId());
    assertThat(ledger.held(student)).isEqualTo(60);
  }

  @Test
  void flashRejectsOtherStudentsAndEarlyInvitations() {
    join(student);
    clock.set(clock.instant().plusSeconds(1));
    UUID other = newStudent();
    join(other);
    var f = offer();
    conflict(() -> booking.claimFlash(other, key(), f.id(), other, true), "NOT_YOUR_TURN");
  }

  @Test
  void flashAdvancesAtExactInvitationExpiry() {
    join(student);
    UUID next = newStudent();
    join(next);
    var f = offer();
    var invitations = repository.invitations(f.id());
    UUID first = invitations.get(0).studentId(), second = invitations.get(1).studentId();
    clock.set(invitations.get(0).expiresAt().toInstant());
    conflict(() -> booking.claimFlash(first, key(), f.id(), first, true), "NOT_YOUR_TURN");
    assertThat(booking.claimFlash(second, key(), f.id(), second, true).getStudentId())
        .isEqualTo(second);
  }

  @Test
  void flashExpiredCannotBeClaimed() {
    join(student);
    var f = offer();
    clock.set(f.expiresAt().toInstant());
    conflict(() -> booking.claimFlash(student, key(), f.id(), student, true), "FLASH_CLOSED");
  }

  @Test
  void cancelledWaitEntryCannotClaim() {
    var w = join(student);
    var f = offer();
    waitlist.cancel(student, key(), w.id());
    conflict(() -> booking.claimFlash(student, key(), f.id(), student, true), "WAITLIST_INACTIVE");
  }

  @Test
  void flashFleetRevalidatedAtClaim() {
    join(student);
    var f = offer();
    fleet.blocked.add(vehicle);
    conflict(
        () -> booking.claimFlash(student, key(), f.id(), student, true), "VEHICLE_UNAVAILABLE");
    assertThat(repository.flash(f.id(), false).orElseThrow().status()).isEqualTo("OPEN");
    assertThat(ledger.held(student)).isZero();
  }

  @Test
  void failedFlashHoldRollsBackEverything() {
    var w = join(student);
    var f = offer();
    ledger.failAfterHold.add(student);
    assertThatThrownBy(() -> booking.claimFlash(student, key(), f.id(), student, true))
        .isInstanceOf(BookingException.class);
    assertThat(ledger.held(student)).isZero();
    assertThat(repository.waitEntry(w.id()).orElseThrow().status()).isEqualTo("ACTIVE");
    assertThat(repository.flash(f.id(), false).orElseThrow().status()).isEqualTo("OPEN");
    assertThat(allocations.busy("STUDENT", student, flashStart, flashStart.plusHours(1), null))
        .isFalse();
  }

  @Test
  void concurrentFlashClaimsProduceOneLesson() throws Exception {
    join(student);
    var f = offer();
    var outcomes =
        race(
            () -> booking.claimFlash(student, key(), f.id(), student, true),
            () -> booking.claimFlash(student, key(), f.id(), student, true));
    assertThat(outcomes.stream().filter(Lesson.class::isInstance)).hasSize(1);
    assertThat(outcomes.stream().filter(BookingException.class::isInstance)).hasSize(1);
    assertThat(ledger.held(student)).isEqualTo(60);
  }

  @Test
  void concurrentFlashReplayReturnsSameLesson() throws Exception {
    join(student);
    var f = offer();
    UUID k = key();
    var outcomes =
        race(
            () -> booking.claimFlash(student, k, f.id(), student, true),
            () -> booking.claimFlash(student, k, f.id(), student, true));
    assertThat(outcomes).allMatch(Lesson.class::isInstance);
    assertThat(outcomes.stream().map(o -> ((Lesson) o).getId()).distinct()).hasSize(1);
  }

  @Test
  void flashCancellationHidesOffer() {
    join(student);
    var f = offer();
    waitlist.cancelFlash(admin, key(), f.id());
    assertThat(waitlist.offers(student, student)).isEmpty();
    conflict(() -> booking.claimFlash(student, key(), f.id(), student, true), "FLASH_CLOSED");
  }

  @Test
  void fulfilledWaitEntryCannotBeCancelled() {
    var w = join(student);
    var f = offer();
    booking.claimFlash(student, key(), f.id(), student, true);
    conflict(() -> waitlist.cancel(student, key(), w.id()), "WAITLIST_FULFILLED");
  }

  @Test
  void examCreationIsIdempotent() {
    UUID k = key();
    var input = sessionInput(instructor, vehicle, start, 2);
    assertThat(exams.create(admin, k, input).id()).isEqualTo(exams.create(admin, k, input).id());
  }

  @Test
  void studentCannotCreateExam() {
    assertThatThrownBy(
            () -> exams.create(student, key(), sessionInput(instructor, vehicle, start, 1)))
        .isInstanceOf(BookingException.class);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 31})
  void examRejectsCapacity(int capacity) {
    assertThatThrownBy(() -> session(capacity)).isInstanceOf(BookingException.class);
  }

  @Test
  void examRegistrationChecksReadiness() {
    var s = session(2);
    readiness.assessments.put(student, new ExamReadiness.Assessment(false, null));
    conflict(() -> exams.register(student, key(), s.id(), student), "STUDENT_NOT_READY");
    assertThat(repository.registrations(s.id())).isEmpty();
  }

  @Test
  void examRegistrationDoesNotChargeLessonMinutes() {
    var s = session(2);
    var r = exams.register(student, key(), s.id(), student);
    assertThat(r.status()).isEqualTo("ACTIVE");
    assertThat(ledger.availableMinutes(student)).isEqualTo(600);
    assertThat(allocations.busy("STUDENT", student, start, start.plusHours(1), null)).isTrue();
  }

  @Test
  void examRegistrationReplaysWithoutDuplicate() {
    var s = session(2);
    UUID k = key();
    assertThat(exams.register(student, k, s.id(), student).id())
        .isEqualTo(exams.register(student, k, s.id(), student).id());
    assertThat(repository.registrations(s.id())).hasSize(1);
  }

  @Test
  void examDuplicateCandidateRejected() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    assertThatThrownBy(() -> exams.register(student, key(), s.id(), student))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void examCapacityProtectedConcurrently() throws Exception {
    var s = session(1);
    UUID other = newStudent();
    var outcomes =
        race(
            () -> exams.register(student, key(), s.id(), student),
            () -> exams.register(other, key(), s.id(), other));
    assertThat(outcomes.stream().filter(Registration.class::isInstance)).hasSize(1);
    assertThat(outcomes.stream().filter(BookingException.class::isInstance)).hasSize(1);
  }

  @ParameterizedTest
  @ValueSource(strings = {"INSTRUCTOR", "VEHICLE"})
  void examBlocksLessonResource(String resource) {
    session(2);
    UUID i = resource.equals("INSTRUCTOR") ? instructor : identity.register(Role.INSTRUCTOR),
        v = resource.equals("VEHICLE") ? vehicle : fleet.register();
    if (!i.equals(instructor))
      planning.create(admin, i, start, start.plusHours(3), InstructorPeriod.Kind.AVAILABLE, null);
    assertThatThrownBy(() -> reserve(student, i, v, start))
        .isInstanceOfAny(BookingException.class, DataIntegrityViolationException.class);
    assertThat(ledger.held(student)).isZero();
  }

  @Test
  void examCandidateCannotHaveOverlappingLesson() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    UUID i = identity.register(Role.INSTRUCTOR), v = fleet.register();
    planning.create(admin, i, start, start.plusHours(3), InstructorPeriod.Kind.AVAILABLE, null);
    assertThatThrownBy(() -> reserve(student, i, v, start))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(ledger.held(student)).isZero();
  }

  @Test
  void lessonBlocksExamCreation() {
    reserve(student, instructor, vehicle, start);
    assertThatThrownBy(() -> session(2))
        .isInstanceOfAny(BookingException.class, DataIntegrityViolationException.class);
  }

  @Test
  void lessonBlocksCandidateRegistration() {
    UUID i = identity.register(Role.INSTRUCTOR), v = fleet.register();
    planning.create(admin, i, start, start.plusHours(3), InstructorPeriod.Kind.AVAILABLE, null);
    reserve(student, i, v, start);
    var s = session(2);
    assertThatThrownBy(() -> exams.register(student, key(), s.id(), student))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(repository.registrations(s.id())).isEmpty();
  }

  @Test
  void directSqlCannotBypassCrossModuleExclusion() {
    var s = session(2);
    assertThatThrownBy(
            () ->
                new TransactionTemplate(manager)
                    .execute(
                        status -> {
                          db.update(
                              "insert into"
                                  + " lessons(id,lesson_type_id,type_name,license_category,duration_minutes,start_time,end_time,status,student_id,instructor_id,vehicle_id,version)"
                                  + " values(?,?,?,?,?,?,?,'CONFIRMED',?,?,?,0)",
                              key(),
                              type.getId(),
                              "Ville",
                              "B",
                              60,
                              start,
                              start.plusHours(1),
                              student,
                              instructor,
                              vehicle);
                          return null;
                        }))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(repository.session(s.id(), false)).isPresent();
  }

  @Test
  void adjacentLessonAfterExamIsAllowed() {
    session(2);
    assertThat(reserve(student, instructor, vehicle, start.plusHours(2)).getStatus())
        .isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void cancellingExamReleasesAllResources() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    exams.cancel(admin, key(), s.id(), s.version());
    assertThat(allocations.busy("STUDENT", student, start, start.plusHours(1), null)).isFalse();
    assertThat(reserve(student, instructor, vehicle, start).getStatus())
        .isEqualTo(LessonStatus.CONFIRMED);
  }

  @Test
  void cancellingRegistrationReleasesOnlyStudent() {
    var s = session(2);
    var r = exams.register(student, key(), s.id(), student);
    exams.cancelRegistration(student, key(), r.id());
    assertThat(allocations.busy("STUDENT", student, start, start.plusHours(1), null)).isFalse();
    assertThat(allocations.busy("INSTRUCTOR", instructor, start, start.plusHours(1), null))
        .isTrue();
  }

  @Test
  void reschedulingExamMovesCandidateAllocations() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    var moved =
        exams.update(
            admin, key(), s.id(), 0, sessionInput(instructor, vehicle, start.plusHours(3), 2));
    assertThat(moved.version()).isEqualTo(1);
    assertThat(allocations.busy("STUDENT", student, start, start.plusHours(1), null)).isFalse();
    assertThat(allocations.busy("STUDENT", student, start.plusHours(3), start.plusHours(4), null))
        .isTrue();
  }

  @Test
  void examRejectsStaleVersion() {
    var s = session(2);
    conflict(() -> exams.cancel(admin, key(), s.id(), 7), "STALE_VERSION");
  }

  @Test
  void reducingCapacityBelowRegistrationsRollsBack() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    UUID other = newStudent();
    exams.register(other, key(), s.id(), other);
    conflict(
        () -> exams.update(admin, key(), s.id(), 0, sessionInput(instructor, vehicle, start, 1)),
        "SESSION_FULL");
    assertThat(repository.session(s.id(), false).orElseThrow().capacity()).isEqualTo(2);
  }

  @Test
  void leaveCannotInvalidateExam() {
    session(2);
    var leave =
        planning.create(
            instructor,
            instructor,
            start,
            start.plusHours(2),
            InstructorPeriod.Kind.LEAVE,
            "Repos");
    assertThatThrownBy(() -> planning.decideLeave(admin, leave.id(), true))
        .isInstanceOf(BookingException.class);
    assertThat(planning.require(leave.id()).status()).isEqualTo(InstructorPeriod.Status.PENDING);
  }

  @Test
  void slotSearchExcludesExams() {
    session(2);
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, vehicle))
        .noneMatch(s -> s.startTime().isBefore(start.plusHours(2)) && s.endTime().isAfter(start));
  }

  @Test
  void studentSeesOnlyOwnExamAndRegistration() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    UUID other = newStudent();
    exams.register(other, key(), s.id(), other);
    assertThat(exams.registrations(student, s.id(), student)).hasSize(1);
    assertThatThrownBy(() -> exams.registrations(student, s.id(), null))
        .isInstanceOf(BookingException.class);
    assertThat(exams.sessions(student, start, start.plusDays(1), student, null)).hasSize(1);
    assertThatThrownBy(() -> exams.sessions(other, start, start.plusDays(1), student, null))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void recommendationRanksPreferredInstructor() {
    UUID second = identity.register(Role.INSTRUCTOR);
    planning.create(
        admin, second, start, start.plusHours(2), InstructorPeriod.Kind.AVAILABLE, null);
    var q =
        new RecommendationService.Query(
            student,
            type.getId(),
            start.toLocalDate(),
            1,
            List.of(instructor, second),
            List.of(vehicle),
            second,
            null,
            5);
    var values = recommendations.recommend(student, q);
    assertThat(values).isNotEmpty();
    assertThat(values.get(0).slot().instructorId()).isEqualTo(second);
    assertThat(values.get(0).score()).isEqualTo(40);
    assertThat(values.get(0).reasons()).isNotEmpty();
    assertThat(ledger.held(student)).isZero();
  }

  @Test
  void recommendationExcludesBusyExam() {
    session(2);
    var q =
        new RecommendationService.Query(
            student,
            type.getId(),
            start.toLocalDate(),
            1,
            List.of(instructor),
            List.of(vehicle),
            null,
            null,
            50);
    assertThat(recommendations.recommend(student, q))
        .noneMatch(
            r ->
                r.slot().startTime().isBefore(start.plusHours(2))
                    && r.slot().endTime().isAfter(start));
  }

  @Test
  void recommendationRejectsInsufficientBalance() {
    UUID empty = identity.register(Role.STUDENT);
    ledger.credit(empty, 0);
    assertThatThrownBy(
            () ->
                recommendations.recommend(
                    empty,
                    new RecommendationService.Query(
                        empty,
                        type.getId(),
                        start.toLocalDate(),
                        1,
                        List.of(instructor),
                        List.of(vehicle),
                        null,
                        null,
                        5)))
        .isInstanceOfSatisfying(
            BookingException.class,
            e -> assertThat(e.getKind()).isEqualTo(BookingException.Kind.INSUFFICIENT_BALANCE));
  }

  @Test
  void recommendationCannotReadAnotherStudent() {
    UUID other = newStudent();
    assertThatThrownBy(
            () ->
                recommendations.recommend(
                    other,
                    new RecommendationService.Query(
                        student,
                        type.getId(),
                        start.toLocalDate(),
                        1,
                        List.of(instructor),
                        List.of(vehicle),
                        null,
                        null,
                        5)))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void rolledBackEventIsNotDurable() {
    UUID id = key();
    new TransactionTemplate(manager)
        .execute(
            status -> {
              facts.record(id, "RolledBack", 0, student, null);
              status.setRollbackOnly();
              return null;
            });
    assertThat(
            db.queryForObject(
                "select count(*) from planning_events where entity_id=?", Integer.class, id))
        .isZero();
  }

  @Test
  void notificationsRemainPendingUntilM4Acknowledges() {
    var w = join(student);
    // Les exécutions successives conservent des faits : ne pas supposer que le nôtre est dans les
    // 1000 premiers.
    assertThat(notifications.pending(1000)).isNotEmpty().hasSizeLessThanOrEqualTo(1000);
    UUID eventId =
        db.queryForObject("select id from planning_events where entity_id=?", UUID.class, w.id());
    notifications.acknowledge(eventId);
    assertThat(
            db.queryForObject(
                "select delivered_at is not null from planning_events where id=?",
                Boolean.class,
                eventId))
        .isTrue();
  }

  @Test
  void restRejectsAnonymousAndIgnoresActorHeader() throws Exception {
    mvc.perform(get("/api/v1/planning/waitlist").header("X-Actor-Id", admin))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void restCreatesWaitEntryAndRejectsMissingCommand() throws Exception {
    var body =
        new WaitInput(student, type.getId(), null, null, flashStart, flashStart.plusHours(2));
    mvc.perform(
            post("/api/v1/planning/waitlist")
                .principal(() -> student.toString())
                .contentType("application/json")
                .content(json.writeValueAsString(body)))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/v1/planning/waitlist")
                .principal(() -> student.toString())
                .header("Idempotency-Key", key())
                .contentType("application/json")
                .content(json.writeValueAsString(body)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("ACTIVE"));
  }

  @Test
  void restCreatesExamAndRegistration() throws Exception {
    var s = session(2);
    mvc.perform(
            post("/api/v1/planning/practical-sessions/" + s.id() + "/registrations")
                .principal(() -> student.toString())
                .header("Idempotency-Key", key())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("studentId", student))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.sessionId").value(s.id().toString()));
  }

  @Test
  void icsContainsAuthorizedLessonsAndExamWithoutPeerData() throws Exception {
    reserve(student, instructor, vehicle, start.plusHours(3));
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    var response =
        mvc.perform(
                get("/api/v1/planning/calendar.ics")
                    .principal(() -> student.toString())
                    .param("start", start.toString())
                    .param("end", start.plusDays(1).toString())
                    .param("studentId", student.toString()))
            .andExpect(status().isOk())
            .andExpect(content().contentType("text/calendar;charset=UTF-8"))
            .andExpect(header().string("Cache-Control", "private, no-store"))
            .andReturn()
            .getResponse();
    String text = response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    assertThat(text)
        .contains("BEGIN:VCALENDAR", "BEGIN:VEVENT", "@lessons.edudrive", "@exams.edudrive")
        .doesNotContain(student.toString(), instructor.toString());
  }

  @Test
  void icsCannotExportAnotherStudent() throws Exception {
    mvc.perform(
            get("/api/v1/planning/calendar.ics")
                .principal(() -> newStudent().toString())
                .param("start", start.toString())
                .param("end", start.plusDays(1).toString())
                .param("studentId", student.toString()))
        .andExpect(status().isForbidden());
  }

  @Test
  void swaggerDocumentsAdvancedRoutes() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/api/v1/planning/recommendations']").exists())
        .andExpect(jsonPath("$.paths['/api/v1/planning/calendar.ics']").exists())
        .andExpect(
            jsonPath("$.paths['/api/v1/planning/practical-sessions/{id}/registrations']").exists());
  }

  @Test
  void lateCancellationAutomaticallyPublishesFlashAfterCommit() {
    var lesson = reserve(student, instructor, vehicle, start);
    UUID waiting = newStudent();
    waitlist.join(
        waiting,
        key(),
        new WaitInput(waiting, type.getId(), instructor, vehicle, start, start.plusHours(1)));
    clock.set(start.minusHours(10).toInstant());
    cancelLate(lesson);
    assertThat(waitlist.offers(waiting, waiting)).hasSize(1);
    assertThat(
            db.queryForObject(
                "select status from planning_flash_releases where lesson_id=?",
                String.class,
                lesson.getId()))
        .isEqualTo("PUBLISHED");
  }

  @Test
  void earlyCancellationDoesNotOpenFlash() {
    var lesson = reserve(student, instructor, vehicle, start);
    booking.cancel(
        student, key(), lesson.getId(), lesson.getVersion(), ChangeRequest.Reason.PERSONAL);
    assertThat(
            db.queryForObject(
                "select count(*) from planning_flash_releases where lesson_id=?",
                Integer.class,
                lesson.getId()))
        .isZero();
  }

  @Test
  void failedNotificationPreparationDoesNotUndoCancellationAndCanRetry() {
    var lesson = reserve(student, instructor, vehicle, start);
    UUID waiting = newStudent();
    waitlist.join(
        waiting,
        key(),
        new WaitInput(waiting, type.getId(), instructor, vehicle, start, start.plusHours(1)));
    readiness.unavailable.add(waiting);
    clock.set(start.minusHours(10).toInstant());
    var cancelled = cancelLate(lesson);
    assertThat(cancelled.getStatus()).isEqualTo(LessonStatus.CANCELLED);
    UUID release =
        db.queryForObject(
            "select id from planning_flash_releases where lesson_id=?", UUID.class, lesson.getId());
    assertThat(
            db.queryForObject(
                "select status from planning_flash_releases where id=?", String.class, release))
        .isEqualTo("PENDING");
    readiness.unavailable.remove(waiting);
    clock.set(clock.instant().plusSeconds(61));
    releaseProcessor.process(release);
    assertThat(waitlist.offers(waiting, waiting)).hasSize(1);
  }

  @Test
  void recommendationsUseConsentedReferenceAndProximity() {
    UUID preferred = identity.register(Role.INSTRUCTOR);
    planning.create(
        admin, preferred, start, start.plusHours(2), InstructorPeriod.Kind.AVAILABLE, null);
    UUID place = key();
    preferences.profiles.put(
        student,
        new RecommendationPreferences.Preferences(
            preferred,
            List.of(
                new RecommendationPreferences.UsualWindow(
                    start.getDayOfWeek(), LocalTime.MIN, LocalTime.MAX)),
            Map.of(preferred, new RecommendationPreferences.MeetingPoint(place, 2.5))));
    var q =
        new RecommendationService.Query(
            student,
            type.getId(),
            start.toLocalDate(),
            1,
            List.of(instructor, preferred),
            List.of(vehicle),
            null,
            null,
            5);
    var result = recommendations.recommend(student, q);
    assertThat(result.get(0).meetingPlaceId()).isEqualTo(place);
    assertThat(result.get(0).distanceKm()).isEqualTo(2.5);
    assertThat(result.get(0).reasons())
        .anyMatch(r -> r.contains("référent"))
        .anyMatch(r -> r.contains("Proximité"));
  }

  @Test
  void recommendationsExplainMissingLocation() {
    var q =
        new RecommendationService.Query(
            student,
            type.getId(),
            start.toLocalDate(),
            1,
            List.of(instructor),
            List.of(vehicle),
            null,
            null,
            1);
    assertThat(recommendations.recommend(student, q).get(0).reasons())
        .anyMatch(r -> r.contains("localisation absente"));
  }

  @Test
  void suggestionBecomingBusyIsRejectedAtConfirmation() {
    var q =
        new RecommendationService.Query(
            student,
            type.getId(),
            start.toLocalDate(),
            1,
            List.of(instructor),
            List.of(vehicle),
            null,
            null,
            1);
    var slot = recommendations.recommend(student, q).get(0).slot();
    reserve(newStudent(), instructor, vehicle, slot.startTime());
    assertThatThrownBy(() -> reserve(student, instructor, vehicle, slot.startTime()))
        .isInstanceOfAny(BookingException.class, DataIntegrityViolationException.class);
    assertThat(ledger.held(student)).isZero();
  }

  @Test
  void reassignmentProposalsExcludeOldLessonWithoutChangingIt() {
    var lesson = reserve(student, instructor, vehicle, start);
    UUID replacement = identity.register(Role.INSTRUCTOR);
    planning.create(
        admin, replacement, start, start.plusHours(2), InstructorPeriod.Kind.AVAILABLE, null);
    fleet.blocked.add(vehicle);
    UUID newVehicle = fleet.register();
    clock.set(start.minusHours(10).toInstant());
    var q =
        new RecommendationService.Query(
            student,
            type.getId(),
            start.toLocalDate(),
            1,
            List.of(replacement),
            List.of(newVehicle),
            replacement,
            null,
            5);
    var proposals = recommendations.reassign(admin, lesson.getId(), q);
    assertThat(proposals).isNotEmpty();
    assertThat(repository.flash(lesson.getId(), false)).isEmpty();
    assertThat(ledger.held(student)).isEqualTo(60);
    assertThatThrownBy(() -> recommendations.reassign(student, lesson.getId(), q))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void examAndLessonCannotWinSameConcurrentResource() throws Exception {
    var outcomes = race(() -> session(2), () -> reserve(student, instructor, vehicle, start));
    assertThat(outcomes.stream().filter(o -> o instanceof Session || o instanceof Lesson))
        .hasSize(1);
    assertThat(
            outcomes.stream()
                .filter(
                    o ->
                        o instanceof BookingException
                            || o instanceof DataIntegrityViolationException))
        .hasSize(1);
  }

  @Test
  void directConcurrentExamInsertsRemainProtected() throws Exception {
    Supplier<Object> insert =
        () ->
            new TransactionTemplate(manager)
                .execute(
                    status -> {
                      UUID id = key();
                      db.update(
                          "insert into practical_sessions"
                              + " values(?,'B',?,?,?,?,2,'Centre','SCHEDULED',0)",
                          id,
                          instructor,
                          vehicle,
                          start,
                          start.plusHours(2));
                      return id;
                    });
    var outcomes = race(insert, insert);
    assertThat(outcomes.stream().filter(UUID.class::isInstance)).hasSize(1);
    assertThat(outcomes.stream().filter(DataIntegrityViolationException.class::isInstance))
        .hasSize(1);
  }

  @Test
  void examRescheduleConflictRollsBackCandidateAndSession() {
    var s = session(2);
    exams.register(student, key(), s.id(), student);
    UUID i = identity.register(Role.INSTRUCTOR), v = fleet.register();
    planning.create(
        admin, i, start.plusHours(3), start.plusHours(5), InstructorPeriod.Kind.AVAILABLE, null);
    reserve(student, i, v, start.plusHours(3));
    assertThatThrownBy(
            () ->
                exams.update(
                    admin,
                    key(),
                    s.id(),
                    0,
                    sessionInput(instructor, vehicle, start.plusHours(3), 2)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(repository.session(s.id(), false).orElseThrow().startTime()).isEqualTo(start);
    assertThat(allocations.busy("STUDENT", student, start, start.plusHours(1), null)).isTrue();
  }

  @Test
  void m3ReceivesPlanningIdentifiersWithoutWritingResults() {
    var session = session(2);
    var registration = exams.register(student, key(), session.id(), student);
    var values = examSchedule.forStudent(student, start, start.plusDays(1));
    assertThat(values).hasSize(1);
    assertThat(values.get(0).sessionId()).isEqualTo(session.id());
    assertThat(values.get(0).registrationId()).isEqualTo(registration.id());
  }

  @Test
  void lessonAndPlanningOutboxesShareDeduplicationIdentifier() {
    var lesson = reserve(student, instructor, vehicle, start);
    assertThat(
            db.queryForObject(
                "select count(*) from booking_events b join planning_events p on b.id=p.id where"
                    + " b.lesson_id=?",
                Integer.class,
                lesson.getId()))
        .isEqualTo(1);
  }

  @Test
  void studentIcsCancelsOnlyTheWithdrawnRegistration() throws Exception {
    var session = session(2);
    var registration = exams.register(student, key(), session.id(), student);
    UUID other = newStudent();
    exams.register(other, key(), session.id(), other);
    exams.cancelRegistration(student, key(), registration.id());
    var response =
        mvc.perform(
                get("/api/v1/planning/calendar.ics")
                    .principal(() -> student.toString())
                    .param("start", start.toString())
                    .param("end", start.plusDays(1).toString())
                    .param("studentId", student.toString()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse();
    assertThat(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8))
        .contains("UID:" + registration.id() + "@exams.edudrive", "STATUS:CANCELLED", "SEQUENCE:1");
    assertThat(repository.session(session.id(), false).orElseThrow().status())
        .isEqualTo("SCHEDULED");
    assertThat(
            repository.registrations(session.id()).stream()
                .filter(r -> r.studentId().equals(other))
                .findFirst()
                .orElseThrow()
                .status())
        .isEqualTo("ACTIVE");
  }
}
