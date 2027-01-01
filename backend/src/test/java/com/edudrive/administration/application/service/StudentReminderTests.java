package com.edudrive.administration.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.edudrive.administration.domain.model.ReminderKind;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.ReminderLog;
import com.edudrive.administration.domain.port.ReminderNotifier;
import com.edudrive.administration.domain.port.ReminderSource;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** Relances de bout en bout : forfaits et dossiers réels, notifications de M4, suivi et audit. */
@SpringBootTest(
    properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
        "edudrive.reminders.student-cron=-"
    })
@Import(TestDatabaseGuard.class)
class StudentReminderTests extends PostgresTestSupport {
  @Autowired StudentReminderService service;
  @Autowired ReminderLog log;
  @Autowired SchoolSettingsService settings;
  @Autowired SchoolCalendar calendar;
  @Autowired PlatformTransactionManager transactions;
  @Autowired JdbcTemplate jdbc;

  private UUID student, offer, pkg;
  private LocalDate today;

  @BeforeEach
  void prepare() {
    today = calendar.today();
    student = UUID.randomUUID();
    offer = UUID.randomUUID();
    jdbc.update("update school_settings set reminder_days = '[0, 3, 7]'");
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Relance', 'STUDENT', 'ACTIVE')",
        student, student + "@relance.test");
    jdbc.update("insert into student_profiles (user_id, license_category) values (?, 'B')", student);
    jdbc.update(
        "insert into package_offers (id, name, license_category, driving_minutes, validity_days)"
            + " values (?, 'Forfait relance', 'B', 1200, 90)", offer);
    completeFile();
  }

  @AfterEach
  void clean() {
    jdbc.update("update school_settings set reminder_days = '[0, 3, 7]'");
    // run() relance aussi les élèves laissés dans la base de test par d'autres scénarios.
    jdbc.update(
        "delete from notification_delivery_attempt where notification_id in"
            + " (select id from notification where idempotency_key like 'm1-reminder:%')");
    jdbc.update("delete from notification where idempotency_key like 'm1-reminder:%'");
    jdbc.update("delete from student_reminder_cases");
    jdbc.update("delete from audit_logs where action = 'STUDENT_REMINDED'");
    jdbc.update("delete from student_packages where student_id = ?", student);
    jdbc.update("delete from package_offers where id = ?", offer);
    jdbc.update("delete from student_documents where student_id = ?", student);
    jdbc.update("delete from users where id = ?", student);
  }

  private void completeFile() {
    for (var type : settings.current().requiredDocuments()) document(type.name(), "VALIDATED", null);
  }

  private void document(String type, String status, LocalDate expiresOn) {
    jdbc.update(
        "insert into student_documents (id, student_id, document_type, status, expires_on, storage_key,"
            + " original_name, content_type, size_bytes, sha256, reviewed_at, rejection_reason)"
            + " values (?, ?, ?, ?, ?, ?, 'a.pdf', 'application/pdf', 10, ?, now(), ?)",
        UUID.randomUUID(), student, type, status, expiresOn, UUID.randomUUID().toString(), "a".repeat(64),
        status.equals("REJECTED") ? "illisible" : null);
  }

  private void givePackage(int totalMinutes, int consumed, LocalDate expiresOn) {
    pkg = UUID.randomUUID();
    jdbc.update(
        "insert into student_packages (id, student_id, offer_id, status, starts_on, expires_on, total_minutes,"
            + " held_minutes, consumed_minutes, total_mock_exams, used_mock_exams)"
            + " values (?, ?, ?, 'ACTIVE', ?, ?, ?, 0, ?, 0, 0)",
        pkg, student, offer, today.minusDays(30), expiresOn, totalMinutes, consumed);
  }

  /** Fait comme si la situation avait été détectée days jours plus tôt. */
  private void age(int days) {
    jdbc.update("update student_reminder_cases set opened_on = opened_on - ? where student_id = ?", days, student);
  }

  private List<String> received() {
    return jdbc.queryForList(
        "select title || ' | ' || body from notification where recipient_id = ? order by created_at, title",
        String.class, student);
  }

  private List<String> steps() {
    return jdbc.queryForList(
        "select c.kind || ' ' || r.step || ' ' || r.channel from student_reminders r"
            + " join student_reminder_cases c on c.id = r.case_id where c.student_id = ? order by c.opened_on, r.step",
        String.class, student);
  }

  @Test
  void aLowBalanceIsRemindedOnceAtEachStep() {
    givePackage(600, 510, today.plusDays(60));
    service.run();
    service.run();
    assertThat(received())
        .containsExactly(
            "Solde de conduite faible | Il vous reste 1 h 30 de conduite sur votre forfait « Forfait relance »."
                + " Contactez le secrétariat pour le compléter.");

    age(3);
    service.run();
    service.run();
    age(4);
    service.run();
    age(20);
    service.run();
    assertThat(steps())
        .containsExactly("PACKAGE_LOW_BALANCE 0 PUSH", "PACKAGE_LOW_BALANCE 1 EMAIL", "PACKAGE_LOW_BALANCE 2 EMAIL");
    assertThat(received()).hasSize(3);

    var traces =
        jdbc.queryForList(
            "select new_values::text from audit_logs where action = 'STUDENT_REMINDED' and entity_id = ? order by occurred_at",
            String.class, student.toString());
    assertThat(traces).hasSize(3);
    assertThat(traces.get(0)).contains("PACKAGE_LOW_BALANCE", "PUSH");
  }

  @Test
  void aSolvedSituationIsClosedAndANewOneStartsAgain() {
    givePackage(600, 510, today.plusDays(60));
    service.run();
    jdbc.update("update student_packages set total_minutes = 1200 where id = ?", pkg);
    service.run();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from student_reminder_cases where student_id = ? and closed_on is null",
                Long.class, student))
        .isZero();
    jdbc.update("update student_packages set consumed_minutes = 1200 where id = ?", pkg);
    service.run();
    assertThat(steps()).containsExactlyInAnyOrder("PACKAGE_LOW_BALANCE 0 PUSH", "PACKAGE_EXHAUSTED 0 PUSH");
  }

  @Test
  void aPackageAboutToExpire() {
    givePackage(600, 0, today.plusDays(5));
    service.run();
    assertThat(steps()).containsExactly("PACKAGE_EXPIRING 0 PUSH");
    assertThat(received().get(0)).contains("10 h", "expire le");
  }

  @Test
  void missingRefusedAndExpiringDocuments() {
    jdbc.update("delete from student_documents where student_id = ?", student);
    document("NATIONAL_ID", "REJECTED", null);
    document("ID_PHOTO", "PENDING", null); // déjà envoyée : rien à demander
    document("MEDICAL_CERTIFICATE", "VALIDATED", today.plusDays(3));
    service.run();
    assertThat(steps()).containsExactlyInAnyOrder("DOCUMENTS_MISSING 0 PUSH", "DOCUMENTS_EXPIRING 0 PUSH");
    assertThat(String.join("\n", received()))
        .contains("CIN (refusé)", "Justificatif de domicile", "Certificat médical (le ")
        .doesNotContain("Photo d'identité");

    // Le nouveau certificat est envoyé : plus de relance d'expiration pendant sa relecture.
    document("MEDICAL_CERTIFICATE", "PENDING", today.plusDays(300));
    age(3);
    service.run();
    assertThat(steps()).filteredOn(s -> s.startsWith("DOCUMENTS_EXPIRING")).hasSize(1);
  }

  @Test
  void suspendedStudentsAndAStoppedCalendarAreLeftAlone() {
    givePackage(600, 510, today.plusDays(60));
    jdbc.update("update student_profiles set status = 'SUSPENDED' where user_id = ?", student);
    service.run();
    assertThat(received()).isEmpty();

    jdbc.update("update student_profiles set status = 'ACTIVE' where user_id = ?", student);
    jdbc.update("update school_settings set reminder_days = '[]'");
    assertThat(service.run()).isZero();
    assertThat(received()).isEmpty();
  }

  @Test
  void twoServersAtTheSameTimeSendOneReminder() throws Exception {
    givePackage(600, 510, today.plusDays(60));
    var pool = Executors.newFixedThreadPool(4);
    try {
      var runs = new ArrayList<Callable<Integer>>();
      for (int i = 0; i < 4; i++) runs.add(service::run);
      for (var run : pool.invokeAll(runs)) run.get();
    } finally {
      pool.shutdown();
    }
    assertThat(received()).hasSize(1);
    assertThat(steps()).hasSize(1);
  }

  @Test
  void aFailedNotificationLeavesNoTraceAndIsRetried() {
    givePackage(600, 510, today.plusDays(60));
    var broken = mock(ReminderNotifier.class);
    doThrow(new IllegalStateException("M4 indisponible")).when(broken).send(any(), any(), any(), any(), any(), any());
    with(List.of(source()), broken).run();
    assertThat(steps()).isEmpty();

    service.run();
    assertThat(steps()).containsExactly("PACKAGE_LOW_BALANCE 0 PUSH");
  }

  @Test
  void aBrokenSourceClosesNothingAndDoesNotStopTheOthers() {
    givePackage(600, 510, today.plusDays(60));
    service.run();
    var broken = mock(ReminderSource.class);
    when(broken.kinds()).thenReturn(Set.of(ReminderKind.PACKAGE_LOW_BALANCE));
    when(broken.needs(any(), any(), any())).thenThrow(new IllegalStateException("panne"));
    var other = mock(ReminderSource.class);
    when(other.kinds()).thenReturn(Set.of(ReminderKind.DOCUMENTS_MISSING));
    when(other.needs(any(), any(), any())).thenReturn(List.of());
    with(List.of(broken, other), mock(ReminderNotifier.class)).run();
    verify(other).needs(any(), any(), any());
    assertThat(
            jdbc.queryForObject(
                "select count(*) from student_reminder_cases where student_id = ? and closed_on is null",
                Long.class, student))
        .isOne();
  }

  @Autowired com.edudrive.packages.infrastructure.integration.PackageReminderSource packageSource;

  private ReminderSource source() {
    return packageSource;
  }

  private StudentReminderService with(List<ReminderSource> sources, ReminderNotifier notifier) {
    return new StudentReminderService(
        sources, log, notifier, settings, calendar, mock(AuditTrail.class), transactions);
  }
}
