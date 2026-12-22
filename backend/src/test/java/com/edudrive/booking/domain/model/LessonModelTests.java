package com.edudrive.booking.domain.model;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.infrastructure.persistence.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class LessonModelTests {
  private final UUID id = UUID.randomUUID(),
      student = UUID.randomUUID(),
      instructor = UUID.randomUUID(),
      vehicle = UUID.randomUUID();
  private final OffsetDateTime start = OffsetDateTime.parse("2030-02-10T10:00:00+01:00");

  private LessonType type(int duration) {
    return new LessonType(id, "Conduite", "B", duration);
  }

  private Lesson lesson() {
    return new Lesson(
        UUID.randomUUID(),
        type(60),
        start,
        start.plusHours(1),
        LessonStatus.REQUESTED,
        student,
        null,
        null);
  }

  @ParameterizedTest
  @ValueSource(ints = {30, 60, 90})
  void acceptsAllowedDurations(int minutes) {
    assertThat(type(minutes).getDurationMinutes()).isEqualTo(minutes);
  }

  @ParameterizedTest
  @ValueSource(ints = {-1, 0, 29, 31, 59, 61, 89, 91, 120})
  void rejectsOtherDurations(int minutes) {
    assertThatIllegalArgumentException().isThrownBy(() -> type(minutes));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t"})
  void rejectsMissingNames(String name) {
    assertThatIllegalArgumentException().isThrownBy(() -> new LessonType(id, name, "B", 60));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {" ", "\t"})
  void rejectsMissingCategories(String category) {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new LessonType(id, "Conduite", category, 60));
  }

  @Test
  void trimsNames() {
    var t = new LessonType(id, " Ville ", " B ", 60);
    assertThat(t.getName()).isEqualTo("Ville");
    assertThat(t.getLicenseCategory()).isEqualTo("B");
  }

  @ParameterizedTest
  @ValueSource(ints = {-60, 0, 30, 59, 61, 90})
  void rejectsInvalidTimes(int minutes) {
    assertThatThrownBy(
            () ->
                new Lesson(
                    UUID.randomUUID(),
                    type(60),
                    start,
                    start.plusMinutes(minutes),
                    LessonStatus.REQUESTED,
                    student,
                    null,
                    null))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void comparesExactInstants() {
    assertThatThrownBy(
            () ->
                new Lesson(
                    UUID.randomUUID(),
                    type(60),
                    start,
                    start.plusHours(1).plusNanos(1),
                    LessonStatus.REQUESTED,
                    student,
                    null,
                    null))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void acceptsDifferentOffsetsForSameDuration() {
    var end = OffsetDateTime.parse("2030-02-10T12:00:00+02:00");
    assertThat(
            new Lesson(
                    UUID.randomUUID(),
                    type(60),
                    start,
                    end,
                    LessonStatus.REQUESTED,
                    student,
                    null,
                    null)
                .getEndTime())
        .isEqualTo(end);
  }

  @Test
  void rejectsMissingStudent() {
    assertThatNullPointerException()
        .isThrownBy(
            () ->
                new Lesson(
                    UUID.randomUUID(),
                    type(60),
                    start,
                    start.plusHours(1),
                    LessonStatus.REQUESTED,
                    null,
                    null,
                    null));
  }

  @Test
  void requiresAssignmentsWhenScheduled() {
    assertThatThrownBy(() -> lesson().schedule(start, null, vehicle))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void statePatternAllowsFullLifecycle() {
    var l =
        lesson()
            .schedule(start, instructor, vehicle)
            .transition(LessonStatus.CONFIRMED, start)
            .transition(LessonStatus.IN_PROGRESS, start)
            .transition(LessonStatus.COMPLETED, start.plusMinutes(50));
    assertThat(l.getActualStartTime()).isEqualTo(start);
    assertThat(l.getActualEndTime()).isEqualTo(start.plusMinutes(50));
    assertThat(l.getStatus()).isEqualTo(LessonStatus.COMPLETED);
  }

  @Test
  void refusesSkippingConfirmation() {
    var l = lesson();
    assertThatThrownBy(() -> l.transition(LessonStatus.IN_PROGRESS, start))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void terminalStatesRefuseAllTransitions() {
    for (var terminal :
        List.of(LessonStatus.COMPLETED, LessonStatus.CANCELLED, LessonStatus.ABSENT))
      for (var next : LessonStatus.values())
        assertThat(LessonStates.of(terminal).allows(next)).isFalse();
  }

  @Test
  void refusesRepeatedStart() {
    var l =
        lesson()
            .schedule(start, instructor, vehicle)
            .transition(LessonStatus.CONFIRMED, start)
            .transition(LessonStatus.IN_PROGRESS, start);
    assertThatThrownBy(() -> l.transition(LessonStatus.IN_PROGRESS, start))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void refusesInvalidActualTimes() {
    var l =
        lesson()
            .schedule(start, instructor, vehicle)
            .transition(LessonStatus.CONFIRMED, start)
            .transition(LessonStatus.IN_PROGRESS, start);
    assertThatThrownBy(() -> l.transition(LessonStatus.COMPLETED, start))
        .isInstanceOf(BookingException.class);
  }

  @Test
  void mapsLessonAndTypeWithoutLosingData() {
    var t = type(60);
    assertThat(LessonTypeMapper.toDomain(LessonTypeMapper.toEntity(t)).getId())
        .isEqualTo(t.getId());
    var l = lesson().schedule(start, instructor, vehicle).transition(LessonStatus.CONFIRMED, start);
    var back =
        LessonMapper.toDomain(
            LessonMapper.toEntity(l, LessonTypeMapper.toEntity(l.getLessonType())));
    assertThat(back.getId()).isEqualTo(l.getId());
    assertThat(back.getStudentId()).isEqualTo(student);
    assertThat(back.getInstructorId()).isEqualTo(instructor);
    assertThat(back.getVehicleId()).isEqualTo(vehicle);
    assertThat(back.getStartTime()).isEqualTo(start);
    assertThat(back.getEndTime()).isEqualTo(start.plusHours(1));
    assertThat(back.getStatus()).isEqualTo(l.getStatus());
    assertThat(back.getVersion()).isEqualTo(l.getVersion());
  }
}
