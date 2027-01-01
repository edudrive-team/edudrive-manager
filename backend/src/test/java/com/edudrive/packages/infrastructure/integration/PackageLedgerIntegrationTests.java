package com.edudrive.packages.infrastructure.integration;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.application.service.BookingService;
import com.edudrive.booking.application.service.LessonTypeService;
import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.model.ChangeRequest;
import com.edudrive.booking.domain.model.Lesson;
import com.edudrive.booking.domain.model.LessonStatus;
import com.edudrive.booking.domain.model.LessonType;
import com.edudrive.booking.domain.port.FleetEligibility;
import com.edudrive.booking.domain.port.PackageLedger;
import com.edudrive.booking.domain.port.StudentAccess;
import com.edudrive.booking.support.M2TestProviders.MutableClock;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.fleet.application.service.BookingFleetEligibility;
import com.edudrive.fleet.application.service.FleetService;
import com.edudrive.fleet.domain.model.FuelType;
import com.edudrive.fleet.web.dto.VehicleRequest;
import com.edudrive.packages.application.service.OfferService;
import com.edudrive.packages.application.service.OfferService.OfferDraft;
import com.edudrive.packages.application.service.PackageService;
import com.edudrive.planning.application.service.PlanningService;
import com.edudrive.planning.domain.model.InstructorPeriod;
import com.edudrive.users.infrastructure.integration.StudentAccessAdapter;
import com.edudrive.users.domain.port.ConfirmedLessons;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Preuve d'intégration M1 + M2 + M4 : vraies réservations de M2 (BookingService) avec les vrais
 * adaptateurs M1 (StudentAccessAdapter + PackageLedgerAdapter) et la vraie flotte de M4
 * (BookingFleetEligibility). Seule l'horloge est simulée, avec la classe de test de M2.
 */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@Import({TestDatabaseGuard.class, PackageLedgerIntegrationTests.Providers.class})
class PackageLedgerIntegrationTests extends PostgresTestSupport {

  @TestConfiguration(proxyBeanMethods = false)
  static class Providers {
    @Bean
    @Primary
    MutableClock testClock() {
      return new MutableClock();
    }
  }

  private static final OffsetDateTime START = OffsetDateTime.parse("2030-01-04T10:00:00Z");

  @Autowired BookingService bookings;
  @Autowired LessonTypeService types;
  @Autowired PlanningService planning;
  @Autowired OfferService offers;
  @Autowired PackageService packages;
  @Autowired PackageLedger ledger;
  @Autowired StudentAccess access;
  @Autowired ConfirmedLessons confirmedLessons;
  @Autowired FleetService fleet;
  @Autowired FleetEligibility eligibility;
  @Autowired MutableClock clock;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager transactions;

  private final List<UUID> users = new ArrayList<>();
  private final List<UUID> offerIds = new ArrayList<>();
  private final List<UUID> typeIds = new ArrayList<>();
  private UUID admin, secretary, student, instructor, vehicle;
  private LessonType type;

  private UUID user(String role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Registre', ?, 'ACTIVE')",
        id, id + "@registre.test", role);
    users.add(id);
    return id;
  }

  /** M4 juge l'état initial à la date réelle et l'aptitude à celle de la leçon : couvrir les deux. */
  private UUID registerVehicle() {
    return fleet
        .register(
            new VehicleRequest(
                "T-" + UUID.randomUUID().toString().substring(0, 13), "Dacia", "Sandero", 2024, "B",
                "MANUAL", FuelType.GASOLINE, new BigDecimal("50"), 0, 10_000,
                LocalDate.of(2020, 1, 1), LocalDate.of(2099, 12, 31), LocalDate.of(2099, 12, 31)))
        .getId();
  }

  @BeforeEach
  void prepare() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
    admin = user("ADMIN");
    secretary = user("SECRETARY");
    student = user("STUDENT");
    jdbc.update("insert into student_profiles (user_id, license_category) values (?, 'B')", student);
    instructor = user("INSTRUCTOR");
    jdbc.update(
        "insert into instructor_categories (instructor_id, license_category) values (?, 'B')",
        instructor);
    vehicle = registerVehicle();
    type = types.create(admin, "Ville " + UUID.randomUUID(), "B", 60);
    typeIds.add(type.getId());
    planning.create(
        admin, instructor, START, START.plusHours(8), InstructorPeriod.Kind.AVAILABLE, null);
  }

  @AfterEach
  void clean() {
    jdbc.update(
        "delete from booking_events where lesson_id in (select id from lessons where student_id = ?)",
        student);
    jdbc.update(
        "delete from booking_commands where lesson_id in (select id from lessons where student_id = ?)",
        student);
    jdbc.update("delete from lessons where student_id = ?", student);
    jdbc.update("delete from fleet_vehicle where id = ?", vehicle);
    jdbc.update("delete from instructor_periods where instructor_id = ?", instructor);
    for (UUID t : typeIds) jdbc.update("delete from lesson_types where id = ?", t);
    for (UUID u : users) {
      jdbc.update(
          "delete from package_ledger_entries where student_package_id in"
              + " (select id from student_packages where student_id = ?)", u);
      jdbc.update(
          "delete from package_holds where student_package_id in"
              + " (select id from student_packages where student_id = ?)", u);
      jdbc.update("delete from student_packages where student_id = ?", u);
    }
    for (UUID o : offerIds) jdbc.update("delete from package_offers where id = ?", o);
    for (UUID u : users) {
      jdbc.update("delete from instructor_categories where instructor_id = ?", u);
      jdbc.update("delete from student_profiles where user_id = ?", u);
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  // --- Outils ---

  private void giveMinutes(int minutes) {
    var offer =
        offers.create(admin, new OfferDraft("Pack " + minutes, "B", minutes, 0, 180, true));
    offerIds.add(offer.id());
    packages.assign(secretary, student, offer.id(), null);
  }

  private Lesson book(UUID actor, OffsetDateTime start, boolean overdraft) {
    return bookings.create(
        actor, UUID.randomUUID(), type.getId(), student, start, instructor, vehicle, true,
        overdraft);
  }

  private Map<String, Object> balance() {
    return jdbc.queryForMap(
        "select total_minutes, held_minutes, consumed_minutes from student_packages"
            + " where student_id = ? and status = 'ACTIVE'", student);
  }

  private List<String> moves() {
    return jdbc.queryForList(
        "select e.entry_type from package_ledger_entries e join student_packages p"
            + " on p.id = e.student_package_id where p.student_id = ? order by e.created_at, e.entry_type",
        String.class, student);
  }

  private Map<String, Object> holdOf(UUID lesson) {
    return jdbc.queryForMap(
        "select status, held_minutes, settled_minutes, overdraft_authorized, closed_at"
            + " from package_holds where lesson_id = ?", lesson);
  }

  /** La somme des mouvements du registre vaut toujours le disponible du forfait. */
  private void assertLedgerMatchesBalance() {
    var row =
        jdbc.queryForMap(
            "select p.total_minutes - p.held_minutes - p.consumed_minutes as available,"
                + " (select sum(minutes_delta) from package_ledger_entries e"
                + "  where e.student_package_id = p.id) as ledger"
                + " from student_packages p where p.student_id = ? and p.status = 'ACTIVE'",
            student);
    assertThat(((Number) row.get("ledger")).intValue())
        .isEqualTo(((Number) row.get("available")).intValue());
  }

  private <T> T inTransaction(java.util.function.Supplier<T> work) {
    return new TransactionTemplate(transactions).execute(t -> work.get());
  }

  private static void assertCode(Throwable e, String code) {
    assertThat(e).isInstanceOf(BookingException.class);
    assertThat(((BookingException) e).getCode()).isEqualTo(code);
  }

  // --- Les vrais adaptateurs sont bien ceux qu'utilise M2 ---

  @Test
  void m2UsesTheRealM1Adapters() {
    assertThat(ledger).isInstanceOf(PackageLedgerAdapter.class);
    assertThat(access).isInstanceOf(StudentAccessAdapter.class);
    assertThat(eligibility).isInstanceOf(BookingFleetEligibility.class);
  }

  // --- Parcours de réservation réels ---

  @Test
  void confirmedBookingHoldsThenCompletedLessonIsSettled() {
    giveMinutes(600);
    var lesson = book(student, START, false);
    assertThat(lesson.getStatus()).isEqualTo(LessonStatus.CONFIRMED);
    assertThat(balance()).containsEntry("held_minutes", 60).containsEntry("consumed_minutes", 0);
    assertThat(ledger.availableMinutes(student)).isEqualTo(540);

    clock.set(START.plusMinutes(5).toInstant());
    lesson = bookings.start(instructor, UUID.randomUUID(), lesson.getId(), lesson.getVersion());
    clock.set(START.plusMinutes(55).toInstant().plusSeconds(20));
    lesson =
        bookings.complete(instructor, UUID.randomUUID(), lesson.getId(), lesson.getVersion(), false);

    // 50 min 20 s réelles -> 51 min facturées ; la retenue de 60 min est remplacée.
    assertThat(lesson.getStatus()).isEqualTo(LessonStatus.COMPLETED);
    assertThat(balance()).containsEntry("held_minutes", 0).containsEntry("consumed_minutes", 51);
    assertThat(moves()).containsExactly("CREDIT", "HOLD", "SETTLE");
    assertThat(holdOf(lesson.getId()))
        .containsEntry("status", "SETTLED")
        .containsEntry("held_minutes", 60)
        .containsEntry("settled_minutes", 51)
        .containsEntry("overdraft_authorized", false);
    assertThat(holdOf(lesson.getId()).get("closed_at")).isNotNull();
    assertLedgerMatchesBalance();
  }

  /** Verrou de la catégorie visée (ProfileService) : une confirmation compte, même annulée. */
  @Test
  void aConfirmedLessonIsRememberedEvenOnceCancelled() {
    giveMinutes(120);
    bookings.create(
        student, UUID.randomUUID(), type.getId(), student, START, instructor, vehicle, false, false);
    assertThat(confirmedLessons.existFor(student)).isFalse();

    var lesson = book(student, START.plusHours(2), false);
    assertThat(confirmedLessons.existFor(student)).isTrue();
    bookings.cancel(
        student, UUID.randomUUID(), lesson.getId(), lesson.getVersion(), ChangeRequest.Reason.PERSONAL);
    assertThat(confirmedLessons.existFor(student)).isTrue();
    assertThat(confirmedLessons.existFor(secretary)).isFalse();
  }

  @Test
  void replayedCancellationReleasesMinutesOnlyOnce() {
    giveMinutes(120);
    var lesson = book(student, START, false);
    UUID command = UUID.randomUUID();
    for (int attempt = 0; attempt < 2; attempt++) {
      bookings.cancel(student, command, lesson.getId(), lesson.getVersion(), ChangeRequest.Reason.PERSONAL);
    }
    assertThat(ledger.availableMinutes(student)).isEqualTo(120);
    assertThat(moves()).containsExactly("CREDIT", "HOLD", "RELEASE");
    assertLedgerMatchesBalance();
  }

  @Test
  void freeCancellationReleasesTheHold() {
    giveMinutes(600);
    var lesson = book(student, START, false);
    bookings.cancel(
        student, UUID.randomUUID(), lesson.getId(), lesson.getVersion(),
        ChangeRequest.Reason.PERSONAL);
    assertThat(balance()).containsEntry("held_minutes", 0).containsEntry("consumed_minutes", 0);
    assertThat(moves()).containsExactly("CREDIT", "HOLD", "RELEASE");
    assertThat(holdOf(lesson.getId()))
        .containsEntry("status", "RELEASED")
        .containsEntry("settled_minutes", null);
    assertLedgerMatchesBalance();
  }

  @Test
  void insufficientBalanceRefusesTheBookingAndLeavesNoTrace() {
    giveMinutes(60);
    book(student, START, false);
    assertThatThrownBy(() -> book(student, START.plusHours(2), false))
        .satisfies(e -> assertCode(e, "INSUFFICIENT_MINUTES"));
    assertThat(balance()).containsEntry("held_minutes", 60);
    assertThat(moves()).containsExactly("CREDIT", "HOLD");
    assertThat(jdbc.queryForObject("select count(*) from lessons where student_id = ?", Long.class, student))
        .isEqualTo(1);
  }

  @Test
  void noPackageMeansNoBooking() {
    assertThatThrownBy(() -> book(student, START, false))
        .satisfies(e -> assertThat(e).isInstanceOf(BookingException.class));
    assertThat(jdbc.queryForObject("select count(*) from lessons where student_id = ?", Long.class, student))
        .isZero();
  }

  @Test
  void holdIsRolledBackWithM2Transaction() {
    giveMinutes(600);
    assertThatThrownBy(
            () ->
                inTransaction(
                    () -> {
                      book(student, START, false);
                      throw new IllegalStateException("échec M2 après la retenue");
                    }))
        .isInstanceOf(IllegalStateException.class);
    // Même transaction : ni leçon, ni retenue, ni ligne de registre ne survivent.
    assertThat(balance()).containsEntry("held_minutes", 0);
    assertThat(moves()).containsExactly("CREDIT");
    assertThat(jdbc.queryForObject(
            "select count(*) from package_holds h join student_packages p on p.id = h.student_package_id"
                + " where p.student_id = ?", Long.class, student))
        .isZero();
    assertThat(jdbc.queryForObject("select count(*) from lessons where student_id = ?", Long.class, student))
        .isZero();
  }

  @Test
  void parallelBookingsCannotSpendTheSameMinutesTwice() throws Exception {
    giveMinutes(60);
    planning.create(
        admin, instructor, START.plusDays(1), START.plusDays(1).plusHours(8),
        InstructorPeriod.Kind.AVAILABLE, null);
    var pool = Executors.newFixedThreadPool(2);
    List<String> results = new ArrayList<>();
    try {
      List<Callable<String>> attempts =
          List.of(START, START.plusDays(1)).stream()
              .<Callable<String>>map(
                  at -> () -> {
                    try {
                      book(student, at, false);
                      return "OK";
                    } catch (BookingException e) {
                      return e.getCode();
                    }
                  })
              .toList();
      for (var f : pool.invokeAll(attempts, 30, TimeUnit.SECONDS)) results.add(f.get());
    } finally {
      pool.shutdownNow();
    }
    assertThat(results).containsExactlyInAnyOrder("OK", "INSUFFICIENT_MINUTES");
    assertThat(balance()).containsEntry("held_minutes", 60);
    assertLedgerMatchesBalance();
  }

  // --- Dérogation de solde ---

  @Test
  void overdraftIsKeptWithTheHoldButDoesNotCoverMore() {
    giveMinutes(30);
    var lesson = book(secretary, START, true);
    assertThat(jdbc.queryForObject(
            "select overdraft_authorized from package_holds where lesson_id = ? and status = 'HELD'",
            Boolean.class, lesson.getId()))
        .isTrue();
    assertThat(ledger.availableMinutes(student)).isEqualTo(-30);
    assertThat(jdbc.queryForObject(
            "select count(*) from audit_logs where actor_id = ? and action = 'BALANCE_OVERRIDE'",
            Long.class, secretary))
        .isEqualTo(1);

    clock.set(START.toInstant());
    lesson = bookings.start(instructor, UUID.randomUUID(), lesson.getId(), lesson.getVersion());

    // Séance plus longue que le volume autorisé : la clôture est refusée sans nouvelle dérogation.
    clock.set(START.plusMinutes(75).toInstant());
    UUID lessonId = lesson.getId();
    long version = lesson.getVersion();
    assertThatThrownBy(() -> bookings.complete(instructor, UUID.randomUUID(), lessonId, version, false))
        .satisfies(e -> assertCode(e, "INSUFFICIENT_MINUTES"));
    assertThat(balance()).containsEntry("held_minutes", 60).containsEntry("consumed_minutes", 0);

    // Le secrétariat accorde la nouvelle dérogation : 75 minutes réglées.
    bookings.complete(secretary, UUID.randomUUID(), lessonId, version, true);
    assertThat(balance()).containsEntry("held_minutes", 0).containsEntry("consumed_minutes", 75);
    assertLedgerMatchesBalance();
  }

  @Test
  void overdraftCoversSettlementUpToTheAuthorizedVolume() {
    giveMinutes(30);
    var lesson = book(secretary, START, true);
    clock.set(START.toInstant());
    lesson = bookings.start(instructor, UUID.randomUUID(), lesson.getId(), lesson.getVersion());
    clock.set(START.plusMinutes(60).toInstant());
    bookings.complete(instructor, UUID.randomUUID(), lesson.getId(), lesson.getVersion(), false);
    assertThat(balance()).containsEntry("held_minutes", 0).containsEntry("consumed_minutes", 60);
    assertLedgerMatchesBalance();
  }

  // --- Contrat du port, appelé directement ---

  @Test
  void writesRequireTheCallerTransaction() {
    giveMinutes(600);
    assertThatThrownBy(() -> ledger.hold(UUID.randomUUID(), student, 60, UUID.randomUUID(), false))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  void sameCommandHasNoSecondEffect() {
    giveMinutes(600);
    UUID lesson = UUID.randomUUID(), holdCmd = UUID.randomUUID(), closeCmd = UUID.randomUUID();
    inTransaction(() -> {
      ledger.hold(lesson, student, 60, holdCmd, false);
      ledger.hold(lesson, student, 60, holdCmd, false);
      return null;
    });
    inTransaction(() -> {
      ledger.hold(lesson, student, 60, holdCmd, false);
      ledger.settle(lesson, student, 45, closeCmd, false);
      ledger.settle(lesson, student, 45, closeCmd, false);
      return null;
    });
    inTransaction(() -> {
      ledger.settle(lesson, student, 45, closeCmd, false);
      return null;
    });
    assertThat(balance()).containsEntry("held_minutes", 0).containsEntry("consumed_minutes", 45);
    assertThat(moves()).containsExactly("CREDIT", "HOLD", "SETTLE");

    // Une commande déjà utilisée ne peut pas servir à autre chose.
    assertThatThrownBy(() -> inTransaction(() -> {
          ledger.hold(UUID.randomUUID(), student, 30, holdCmd, false);
          return null;
        }))
        .satisfies(e -> assertCode(e, "COMMAND_ALREADY_USED"));
    assertLedgerMatchesBalance();
  }

  @Test
  void aLessonIsClosedOnlyOnce() {
    giveMinutes(600);
    UUID lesson = UUID.randomUUID();
    inTransaction(() -> {
      ledger.hold(lesson, student, 60, UUID.randomUUID(), false);
      ledger.release(lesson, student, UUID.randomUUID());
      return null;
    });
    assertThatThrownBy(() -> inTransaction(() -> {
          ledger.settle(lesson, student, 60, UUID.randomUUID(), false);
          return null;
        }))
        .satisfies(e -> assertCode(e, "LESSON_ALREADY_CLOSED"));
    assertThatThrownBy(() -> inTransaction(() -> {
          ledger.release(lesson, student, UUID.randomUUID());
          return null;
        }))
        .satisfies(e -> assertCode(e, "LESSON_ALREADY_CLOSED"));
    assertThatThrownBy(() -> inTransaction(() -> {
          ledger.hold(lesson, student, 60, UUID.randomUUID(), false);
          return null;
        }))
        .satisfies(e -> assertCode(e, "LESSON_ALREADY_HELD"));
    assertThatThrownBy(() -> inTransaction(() -> {
          ledger.release(UUID.randomUUID(), student, UUID.randomUUID());
          return null;
        }))
        .satisfies(e -> assertCode(e, "NO_HOLD"));
    assertThat(moves()).containsExactly("CREDIT", "HOLD", "RELEASE");
    assertLedgerMatchesBalance();
  }

  @Test
  void databaseAlsoRefusesASecondClosure() {
    giveMinutes(600);
    UUID lesson = UUID.randomUUID();
    inTransaction(() -> {
      ledger.hold(lesson, student, 60, UUID.randomUUID(), false);
      ledger.release(lesson, student, UUID.randomUUID());
      return null;
    });
    UUID pkg = jdbc.queryForObject(
        "select id from student_packages where student_id = ?", UUID.class, student);
    assertThatThrownBy(() -> jdbc.update(
            "insert into package_ledger_entries (id, student_package_id, entry_type, minutes_delta,"
                + " lesson_id, command_id) values (?, ?, 'SETTLE', 0, ?, ?)",
            UUID.randomUUID(), pkg, lesson, UUID.randomUUID()))
        .hasMessageContaining("package_ledger_one_closure_per_lesson");
    // Et une retenue close ne peut pas redevenir ouverte ni être close sans date.
    assertThatThrownBy(() -> jdbc.update(
            "update package_holds set status = 'SETTLED', settled_minutes = null where lesson_id = ?",
            lesson))
        .hasMessageContaining("package_holds_closure_consistent");
    assertThatThrownBy(() -> jdbc.update(
            "insert into package_holds (lesson_id, student_package_id, held_minutes)"
                + " values (?, ?, 30)", lesson, pkg))
        .hasMessageContaining("package_holds_pkey");
  }

  @Test
  void packageWithPendingHoldsCannotBeReplaced() {
    giveMinutes(600);
    book(student, START, false);
    jdbc.update(
        "update student_packages set starts_on = '2029-06-01', expires_on = '2029-12-31'"
            + " where student_id = ?", student);
    var offer = offers.create(admin, new OfferDraft("Pack suite", "B", 600, 0, 180, true));
    offerIds.add(offer.id());
    assertThatThrownBy(() -> packages.assign(secretary, student, offer.id(), null))
        .hasFieldOrPropertyWithValue("code", "PACKAGE_HAS_HOLDS");
  }
}
