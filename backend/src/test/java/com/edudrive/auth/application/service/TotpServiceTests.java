package com.edudrive.auth.application.service;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.auth.domain.model.Base32;
import com.edudrive.auth.domain.model.Totp;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Service TOTP sur la vraie base : chiffrement en base, activation, rejeu, secours, réinitialisation. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@Import(TestDatabaseGuard.class)
class TotpServiceTests extends PostgresTestSupport {
  @Autowired TotpService totp;
  @Autowired UserAccounts users;
  @Autowired JdbcTemplate jdbc;

  private UUID admin;
  private UUID otherAdmin;

  private UUID insert(String role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Totp', ?, 'ACTIVE')",
        id, id + "@totp.test", role);
    return id;
  }

  @BeforeEach
  void create() {
    admin = insert("ADMIN");
    otherAdmin = insert("ADMIN");
  }

  @AfterEach
  void clean() {
    for (UUID u : List.of(admin, otherAdmin)) {
      jdbc.update("delete from audit_logs where entity_id = ?", u.toString());
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private static String codeAt(byte[] secret, long step) {
    return Totp.code(secret, step, Totp.DIGITS);
  }

  private List<String> actions() {
    return jdbc.queryForList(
        "select action from audit_logs where entity_id = ? order by occurred_at, seq", String.class, admin.toString());
  }

  /** Active le TOTP et renvoie le secret, comme le ferait l'application d'authentification. */
  private byte[] enroll() {
    var enrollment = totp.startEnrollment(users.findById(admin).orElseThrow());
    byte[] secret = Base32.decode(enrollment.secret());
    totp.confirmEnrollment(admin, codeAt(secret, Totp.stepAt(Instant.now())));
    return secret;
  }

  @Test
  void enrollmentStoresOnlyAnEncryptedSecretAndNeedsAValidFirstCode() {
    var enrollment = totp.startEnrollment(users.findById(admin).orElseThrow());
    assertThat(enrollment.otpauthUri())
        .startsWith("otpauth://totp/EduDrive%20Manager:" + admin + "%40totp.test?secret=" + enrollment.secret())
        .contains("issuer=EduDrive%20Manager", "digits=6", "period=30");

    String stored = jdbc.queryForObject("select totp_secret from users where id = ?", String.class, admin);
    assertThat(stored).startsWith("v1:").doesNotContain(enrollment.secret());
    assertThat(totp.enabled(admin)).isFalse();

    assertThatThrownBy(() -> totp.confirmEnrollment(admin, "000000"))
        .isInstanceOf(ApiException.class)
        .extracting(e -> ((ApiException) e).getCode())
        .isIn("INVALID_TOTP_CODE");
    assertThat(totp.enabled(admin)).isFalse();

    byte[] secret = Base32.decode(enrollment.secret());
    List<String> recovery = totp.confirmEnrollment(admin, codeAt(secret, Totp.stepAt(Instant.now())));
    assertThat(recovery).hasSize(TotpService.RECOVERY_CODES).doesNotHaveDuplicates()
        .allMatch(c -> c.matches("[A-Z2-9]{4}-[A-Z2-9]{4}"));
    assertThat(totp.enabled(admin)).isTrue();
    assertThat(totp.remainingRecoveryCodes(admin)).isEqualTo(10);
    // Codes de secours hachés : aucun n'apparaît en clair en base.
    assertThat(jdbc.queryForList("select code_hash from totp_recovery_codes where user_id = ?", String.class, admin))
        .hasSize(10).noneMatch(h -> recovery.stream().anyMatch(c -> h.contains(c.replace("-", ""))));
    assertThat(actions()).containsExactly("TOTP_FAILED", "TOTP_ENROLLED");

    assertThatThrownBy(() -> totp.startEnrollment(users.findById(admin).orElseThrow()))
        .extracting(e -> ((ApiException) e).getCode()).isEqualTo("TOTP_ALREADY_ENABLED");
  }

  @Test
  void aCodeWorksOnceAndTheNextOneWorks() {
    byte[] secret = enroll();
    long step = Totp.stepAt(Instant.now());
    // Le code de l'activation (même pas de temps) ne peut pas resservir.
    assertThat(totp.verify(admin, codeAt(secret, step))).isFalse();
    assertThat(totp.verify(admin, codeAt(secret, step + 1))).isTrue();
    assertThat(totp.verify(admin, codeAt(secret, step + 1))).isFalse();
    assertThat(totp.verify(admin, "123")).isFalse();
  }

  @Test
  void recoveryCodesAreSingleUseAndToleratePresentation() {
    var enrollment = totp.startEnrollment(users.findById(admin).orElseThrow());
    byte[] secret = Base32.decode(enrollment.secret());
    List<String> codes = totp.confirmEnrollment(admin, codeAt(secret, Totp.stepAt(Instant.now())));

    String first = codes.get(0);
    assertThat(totp.useRecoveryCode(admin, " " + first.toLowerCase().replace("-", " ") + " ")).isTrue();
    assertThat(totp.useRecoveryCode(admin, first)).isFalse();
    assertThat(totp.remainingRecoveryCodes(admin)).isEqualTo(9);
    // Le code d'un compte ne vaut pas pour un autre.
    assertThat(totp.useRecoveryCode(otherAdmin, codes.get(1))).isFalse();
    assertThat(actions()).contains("RECOVERY_CODE_USED");
  }

  @Test
  void onlyAnotherAdminCanResetAndResetRemovesEverything() {
    enroll();
    assertThatThrownBy(() -> totp.reset(admin, admin))
        .extracting(e -> ((ApiException) e).getCode()).isEqualTo("SELF_TOTP_RESET");
    assertThat(totp.enabled(admin)).isTrue();

    totp.reset(otherAdmin, admin);
    assertThat(totp.enabled(admin)).isFalse();
    assertThat(jdbc.queryForObject("select totp_secret from users where id = ?", String.class, admin)).isNull();
    assertThat(totp.remainingRecoveryCodes(admin)).isZero();
    assertThat(jdbc.queryForObject(
            "select actor_id from audit_logs where action = 'TOTP_RESET' and entity_id = ?", UUID.class, admin.toString()))
        .isEqualTo(otherAdmin);
  }

  @Test
  void databaseRefusesAnEnabledTotpWithoutSecret() {
    assertThatThrownBy(() -> jdbc.update("update users set totp_enabled = true where id = ?", admin))
        .hasMessageContaining("users_totp_enabled_has_secret");
  }
}
