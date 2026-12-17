package com.edudrive.users.infrastructure.integration;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.StudentAccess;
import com.edudrive.booking.domain.port.StudentAccess.Permission;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** Adaptateur réel, branché sur la base et sur les routes de M2, sans les substituts de M2. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class StudentAccessAdapterTests extends PostgresTestSupport {
  @Autowired StudentAccess access;
  @Autowired JdbcTemplate jdbc;
  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;
  @Autowired TransactionTemplate transaction;

  private final List<UUID> created = new ArrayList<>();
  private final List<UUID> lessonTypes = new ArrayList<>();
  private UUID admin, secretary, student, otherStudent, instructor, referent;

  private UUID user(UserRole role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Rbac', ?, 'ACTIVE')",
        id,
        id + "@rbac.test",
        role.name());
    created.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    admin = user(UserRole.ADMIN);
    secretary = user(UserRole.SECRETARY);
    instructor = user(UserRole.INSTRUCTOR);
    referent = user(UserRole.INSTRUCTOR);
    student = user(UserRole.STUDENT);
    otherStudent = user(UserRole.STUDENT);
    for (UUID s : List.of(student, otherStudent))
      jdbc.update(
          "insert into student_profiles (user_id, license_category, referent_instructor_id)"
              + " values (?, 'B', ?)",
          s,
          referent);
    jdbc.update(
        "insert into instructor_categories (instructor_id, license_category) values (?, 'B')",
        instructor);
  }

  @AfterEach
  void clean() {
    for (UUID id : lessonTypes) jdbc.update("delete from lesson_types where id = ?", id);
    for (UUID id : created) {
      jdbc.update("delete from audit_logs where actor_id = ?", id);
      jdbc.update("delete from student_profiles where user_id = ?", id);
    }
    for (UUID id : created) jdbc.update("delete from users where id = ?", id);
  }

  private void allowed(UUID actor, Permission p, UUID s, UUID i) {
    assertThatCode(() -> access.requirePermission(actor, p, s, i)).doesNotThrowAnyException();
  }

  private void denied(UUID actor, Permission p, UUID s, UUID i) {
    assertThatThrownBy(() -> access.requirePermission(actor, p, s, i))
        .isInstanceOfSatisfying(
            BookingException.class,
            e -> assertThat(e.getKind()).isEqualTo(BookingException.Kind.FORBIDDEN));
  }

  private static void conflict(Runnable call, String code) {
    assertThatThrownBy(call::run)
        .isInstanceOfSatisfying(
            BookingException.class,
            e -> {
              assertThat(e.getKind()).isEqualTo(BookingException.Kind.CONFLICT);
              assertThat(e.getCode()).isEqualTo(code);
            });
  }

  private void disable(UUID id) {
    jdbc.update("update users set status = 'DISABLED' where id = ?", id);
  }

  @Test
  void resolvesOnlyActiveAccounts() {
    assertThat(access.resolveActor(student.toString())).isEqualTo(student);
    disable(student);
    for (String name : List.of(student.toString(), UUID.randomUUID().toString(), "pas-un-uuid"))
      assertThatIllegalArgumentException().isThrownBy(() -> access.resolveActor(name));
  }

  @Test
  void studentActsOnlyForHimself() {
    allowed(student, Permission.REQUEST_LESSON, student, instructor);
    denied(student, Permission.REQUEST_LESSON, otherStudent, instructor);
    denied(student, Permission.RUN_LESSON, student, instructor);
    denied(student, Permission.OVERRIDE_BALANCE, student, instructor);
    allowed(student, Permission.VIEW_TYPES, null, null);
  }

  @Test
  void instructorRunsOnlyHisLessonsAndReferentOnlyReads() {
    allowed(instructor, Permission.RUN_LESSON, student, instructor);
    denied(instructor, Permission.RUN_LESSON, student, referent);
    allowed(referent, Permission.VIEW_LESSON, student, instructor);
    allowed(referent, Permission.VIEW_CALENDAR, student, null);
    denied(referent, Permission.RUN_LESSON, student, instructor);
    denied(instructor, Permission.VIEW_LESSON, student, referent);
  }

  @Test
  void staffMayDoEverythingUnlessDisabled() {
    for (Permission p : Permission.values()) {
      allowed(admin, p, student, instructor);
      allowed(secretary, p, student, instructor);
    }
    disable(secretary);
    denied(secretary, Permission.VIEW_TYPES, null, null);
  }

  @Test
  void balanceOverrideIsTracedInTheCallerTransaction() {
    transaction.executeWithoutResult(
        t -> access.requirePermission(secretary, Permission.OVERRIDE_BALANCE, student, instructor));
    transaction.executeWithoutResult(
        t -> {
          access.requirePermission(admin, Permission.OVERRIDE_BALANCE, student, instructor);
          t.setRollbackOnly(); // opération de M2 annulée : la trace aussi
        });
    var rows =
        jdbc.queryForList(
            "select actor_id, action, entity_id from audit_logs where entity_id = ?",
            student.toString());
    assertThat(rows).singleElement().satisfies(r -> {
      assertThat(r.get("actor_id")).isEqualTo(secretary);
      assertThat(r.get("action")).isEqualTo("BALANCE_OVERRIDE");
    });
  }

  @Test
  void studentMustBeActiveWithTheRightCategory() {
    assertThatCode(() -> access.requireEligibleStudent(admin, student, "B"))
        .doesNotThrowAnyException();
    conflict(() -> access.requireEligibleStudent(admin, student, "C"), "STUDENT_NOT_ELIGIBLE");
    conflict(() -> access.requireEligibleStudent(admin, instructor, "B"), "STUDENT_NOT_ELIGIBLE");
    conflict(() -> access.requireEligibleStudent(admin, null, "B"), "STUDENT_NOT_ELIGIBLE");
    jdbc.update("update student_profiles set status = 'SUSPENDED' where user_id = ?", student);
    conflict(() -> access.requireEligibleStudent(admin, student, "B"), "STUDENT_NOT_ELIGIBLE");
    disable(otherStudent);
    conflict(
        () -> access.requireEligibleStudent(admin, otherStudent, "B"), "STUDENT_NOT_ELIGIBLE");
  }

  @Test
  void instructorMustTeachTheCategory() {
    assertThatCode(() -> access.requireQualifiedInstructor(admin, instructor, "B"))
        .doesNotThrowAnyException();
    assertThatCode(() -> access.requireQualifiedInstructor(admin, referent, null))
        .doesNotThrowAnyException();
    conflict(
        () -> access.requireQualifiedInstructor(admin, referent, "B"), "INSTRUCTOR_NOT_QUALIFIED");
    conflict(
        () -> access.requireQualifiedInstructor(admin, instructor, "C"),
        "INSTRUCTOR_NOT_QUALIFIED");
    conflict(
        () -> access.requireQualifiedInstructor(admin, student, null), "INSTRUCTOR_NOT_QUALIFIED");
  }

  // --- De bout en bout : JWT de M1, routes de M2 ---

  private String bearer(UUID id, UserRole role) {
    return "Bearer " + jwt.createAccessToken(new AuthenticatedUser(id, role));
  }

  @Test
  void m2RoutesUseTheJwtAndTheRbac() throws Exception {
    mvc.perform(get("/api/v1/lesson-types")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/v1/lesson-types").header("Authorization", bearer(student, UserRole.STUDENT)))
        .andExpect(status().isOk());

    String body = "{\"name\":\"Nuit\",\"licenseCategory\":\"B\",\"durationMinutes\":60}";
    mvc.perform(
            post("/api/v1/lesson-types")
                .header("Authorization", bearer(student, UserRole.STUDENT))
                .contentType("application/json")
                .content(body))
        .andExpect(status().isForbidden());
    var result =
        mvc.perform(
                post("/api/v1/lesson-types")
                    .header("Authorization", bearer(admin, UserRole.ADMIN))
                    .contentType("application/json")
                    .content(body))
            .andExpect(status().isCreated())
            .andReturn();
    lessonTypes.add(
        UUID.fromString(
            com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id")));
  }

  /**
   * Le rôle est relu en base : un jeton ADMIN d'un compte devenu élève ne donne plus rien, et le
   * jeton d'un compte désactivé est écarté dès le filtre JWT, avant M2.
   */
  @Test
  void m2RoutesFollowTheDatabaseNotTheTokenClaims() throws Exception {
    String token = bearer(admin, UserRole.ADMIN);
    jdbc.update("update users set role = 'STUDENT' where id = ?", admin);
    mvc.perform(
            post("/api/v1/lesson-types")
                .header("Authorization", token)
                .contentType("application/json")
                .content("{\"name\":\"Nuit\",\"licenseCategory\":\"B\",\"durationMinutes\":60}"))
        .andExpect(status().isForbidden());
    disable(admin);
    mvc.perform(get("/api/v1/lesson-types").header("Authorization", token))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
  }
}
