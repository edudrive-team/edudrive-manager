package com.edudrive.planning;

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
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@Import({M2TestProviders.class, com.edudrive.booking.support.TestDatabaseGuard.class})
class PlanningTests extends PostgresTestSupport {
  @Autowired PlanningService planning;
  @Autowired LessonTypeService types;
  @Autowired LessonRepository lessons;
  @Autowired Identity identity;
  @Autowired MutableClock clock;
  UUID admin, instructor, student;
  LessonType type;
  final OffsetDateTime start = OffsetDateTime.parse("2030-01-04T10:00:00Z");

  @BeforeEach
  void prepare() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
    admin = identity.register(Role.ADMIN);
    instructor = identity.register(Role.INSTRUCTOR);
    student = identity.register(Role.STUDENT);
    type = types.create(admin, "Ville", "B", 60);
  }

  InstructorPeriod available(OffsetDateTime a, OffsetDateTime b) {
    return planning.create(admin, instructor, a, b, InstructorPeriod.Kind.AVAILABLE, null);
  }

  @Test
  void computesSlotsWithoutStoringThem() {
    available(start, start.plusHours(2));
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .hasSize(3);
  }

  @Test
  void combinesAdjacentAvailability() {
    available(start, start.plusHours(1));
    available(start.plusHours(1), start.plusHours(2));
    assertThat(
            planning.covers(
                planning.list(admin, start, start.plusHours(2), instructor),
                start.plusMinutes(30),
                start.plusMinutes(90)))
        .isTrue();
  }

  @Test
  void unavailabilityRemovesOverlappingSlots() {
    available(start, start.plusHours(2));
    planning.create(
        admin,
        instructor,
        start.plusMinutes(30),
        start.plusHours(1),
        InstructorPeriod.Kind.UNAVAILABLE,
        "Rendez-vous");
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .hasSize(1);
  }

  @Test
  void pendingLeaveDoesNotBlockUntilApproved() {
    available(start, start.plusHours(2));
    var p =
        planning.create(
            instructor,
            instructor,
            start,
            start.plusHours(2),
            InstructorPeriod.Kind.LEAVE,
            "Congé");
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .hasSize(3);
    planning.decideLeave(admin, p.id(), true);
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .isEmpty();
  }

  @Test
  void rejectedLeaveDoesNotBlock() {
    available(start, start.plusHours(2));
    var p =
        planning.create(
            instructor,
            instructor,
            start,
            start.plusHours(2),
            InstructorPeriod.Kind.LEAVE,
            "Congé");
    assertThat(planning.decideLeave(admin, p.id(), false).status())
        .isEqualTo(InstructorPeriod.Status.REJECTED);
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .hasSize(3);
  }

  @Test
  void refusesInvalidInterval() {
    assertThatThrownBy(() -> available(start, start)).isInstanceOf(BookingException.class);
  }

  @Test
  void refusesStudentManagingAvailability() {
    assertThatThrownBy(
            () ->
                planning.create(
                    student,
                    instructor,
                    start,
                    start.plusHours(1),
                    InstructorPeriod.Kind.AVAILABLE,
                    null))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void refusesInstructorApprovingOwnLeave() {
    var p =
        planning.create(
            instructor,
            instructor,
            start,
            start.plusHours(1),
            InstructorPeriod.Kind.LEAVE,
            "Congé");
    assertThatThrownBy(() -> planning.decideLeave(instructor, p.id(), true))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void cannotRemoveAvailabilityUsedByLesson() {
    var p = available(start, start.plusHours(2));
    lessons.save(
        new Lesson(
            UUID.randomUUID(),
            type,
            start,
            start.plusHours(1),
            LessonStatus.SCHEDULED,
            student,
            instructor,
            UUID.randomUUID()));
    assertThatThrownBy(() -> planning.cancel(admin, p.id())).isInstanceOf(BookingException.class);
    assertThat(planning.require(p.id()).status()).isEqualTo(InstructorPeriod.Status.APPROVED);
  }

  @Test
  void cannotApproveLeaveOverLesson() {
    available(start, start.plusHours(2));
    lessons.save(
        new Lesson(
            UUID.randomUUID(),
            type,
            start,
            start.plusHours(1),
            LessonStatus.SCHEDULED,
            student,
            instructor,
            UUID.randomUUID()));
    var p =
        planning.create(
            instructor,
            instructor,
            start,
            start.plusHours(2),
            InstructorPeriod.Kind.LEAVE,
            "Congé");
    assertThatThrownBy(() -> planning.decideLeave(admin, p.id(), true))
        .isInstanceOf(BookingException.class);
    assertThat(planning.require(p.id()).status()).isEqualTo(InstructorPeriod.Status.PENDING);
  }

  @Test
  void changesAndCancelsAvailability() {
    var p = available(start, start.plusHours(1));
    planning.update(admin, p.id(), start, start.plusHours(2), null);
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .hasSize(3);
    planning.cancel(admin, p.id());
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 60, student, null))
        .isEmpty();
  }

  @Test
  void filtersDuration() {
    available(start, start.plusHours(2));
    assertThat(
            planning.slots(
                student, start.toLocalDate(), instructor, type.getId(), 30, student, null))
        .isEmpty();
  }

  @Test
  void protectsGlobalCalendar() {
    assertThatThrownBy(() -> planning.calendar(student, start, start.plusDays(7), null, null, null))
        .isInstanceOf(BookingException.class);
    assertThat(planning.calendar(admin, start, start.plusDays(7), null, instructor, null))
        .isEmpty();
  }
}
