package com.edudrive.planning;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.support.*;
import com.edudrive.booking.support.M2TestProviders.*;
import com.edudrive.planning.application.service.*;
import com.edudrive.planning.application.service.WaitlistService.*;
import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import com.edudrive.planning.domain.model.InstructorPeriod;
import com.edudrive.planning.domain.port.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
      "edudrive.planning.flash-cohort-size=2"
    })
@Import({M2TestProviders.class, TestDatabaseGuard.class, AdvancedTestProviders.class})
class FlashCohortTests extends PostgresTestSupport {
  @Autowired Identity identity;
  @Autowired Fleet fleet;
  @Autowired Ledger ledger;
  @Autowired MutableClock clock;
  @Autowired LessonTypeService types;
  @Autowired PlanningService planning;
  @Autowired WaitlistService waitlist;
  @Autowired BookingService booking;
  @Autowired AdvancedPlanningRepository repository;
  UUID admin, instructor, vehicle, first, second;
  LessonType type;
  final OffsetDateTime start = OffsetDateTime.parse("2030-01-02T10:00:00Z");

  UUID student() {
    UUID s = identity.register(Role.STUDENT);
    ledger.credit(s, 600);
    return s;
  }

  void join(UUID student) {
    waitlist.join(
        student,
        UUID.randomUUID(),
        new WaitInput(student, type.getId(), instructor, vehicle, start, start.plusHours(1)));
  }

  @BeforeEach
  void prepare() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
    admin = identity.register(Role.ADMIN);
    instructor = identity.register(Role.INSTRUCTOR);
    vehicle = fleet.register();
    first = student();
    second = student();
    type = types.create(admin, "Flash", "B", 60);
    planning.create(
        admin, instructor, start, start.plusHours(2), InstructorPeriod.Kind.AVAILABLE, null);
    join(first);
    clock.set(clock.instant().plusSeconds(1));
    join(second);
  }

  Flash offer() {
    return waitlist.publish(
        admin, UUID.randomUUID(), new FlashInput(type.getId(), instructor, vehicle, start));
  }

  @Test
  void cohortMembersHaveSameConfirmationWindow() {
    UUID third = student();
    clock.set(clock.instant().plusSeconds(1));
    join(third);
    var f = offer();
    var invitations = repository.invitations(f.id());
    assertThat(invitations.get(0).opensAt()).isEqualTo(invitations.get(1).opensAt());
    assertThat(waitlist.offers(first, first)).hasSize(1);
    assertThat(waitlist.offers(second, second)).hasSize(1);
    assertThat(waitlist.offers(third, third)).isEmpty();
  }

  @Test
  void firstConcurrentConfirmationInCohortWinsExactlyOnce() throws Exception {
    var f = offer();
    var pool = Executors.newFixedThreadPool(2);
    var gate = new CountDownLatch(1);
    try {
      List<Future<Object>> jobs = new ArrayList<>();
      for (UUID student : List.of(first, second))
        jobs.add(
            pool.submit(
                () -> {
                  gate.await();
                  try {
                    return booking.claimFlash(student, UUID.randomUUID(), f.id(), student, true);
                  } catch (Exception e) {
                    return e;
                  }
                }));
      gate.countDown();
      List<Object> outcomes = new ArrayList<>();
      for (var job : jobs) outcomes.add(job.get(15, TimeUnit.SECONDS));
      assertThat(outcomes.stream().filter(Lesson.class::isInstance)).hasSize(1);
      assertThat(outcomes.stream().filter(BookingException.class::isInstance)).hasSize(1);
      assertThat(ledger.held(first) + ledger.held(second)).isEqualTo(60);
    } finally {
      pool.shutdownNow();
    }
  }
}
