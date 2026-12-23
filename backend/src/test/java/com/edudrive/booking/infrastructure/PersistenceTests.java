package com.edudrive.booking.infrastructure;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@org.springframework.context.annotation.Import(com.edudrive.booking.support.TestDatabaseGuard.class)
class PersistenceTests extends com.edudrive.booking.support.PostgresTestSupport {
  @Autowired LessonRepository lessons;
  @Autowired LessonTypeRepository types;

  @Test
  void persistsAndReadsLesson() {
    var t = types.save(new LessonType(UUID.randomUUID(), "Ville", "B", 60));
    var start = OffsetDateTime.parse("2030-03-12T10:00:00+01:00");
    var lesson =
        lessons.save(
            new Lesson(
                UUID.randomUUID(),
                t,
                start,
                start.plusHours(1),
                LessonStatus.REQUESTED,
                UUID.randomUUID(),
                null,
                null));
    var read = lessons.find(lesson.getId()).orElseThrow();
    assertThat(read.getStartTime().toInstant()).isEqualTo(start.toInstant());
    assertThat(read.getLessonType().getDurationMinutes()).isEqualTo(60);
    assertThat(read.getStatus()).isEqualTo(LessonStatus.REQUESTED);
    assertThat(read.getVersion()).isZero();
  }

  @Test
  void preservesTypeSnapshotAfterCatalogChange() {
    var id = UUID.randomUUID();
    var t = types.save(new LessonType(id, "Ancien", "B", 30));
    var start = OffsetDateTime.parse("2030-03-13T10:00:00Z");
    var saved =
        lessons.save(
            new Lesson(
                UUID.randomUUID(),
                t,
                start,
                start.plusMinutes(30),
                LessonStatus.REQUESTED,
                UUID.randomUUID(),
                null,
                null));
    types.save(new LessonType(id, "Nouveau", "C", 90));
    var read = lessons.find(saved.getId()).orElseThrow();
    assertThat(read.getLessonType().getName()).isEqualTo("Ancien");
    assertThat(read.getLessonType().getLicenseCategory()).isEqualTo("B");
    assertThat(read.getLessonType().getDurationMinutes()).isEqualTo(30);
  }
}
