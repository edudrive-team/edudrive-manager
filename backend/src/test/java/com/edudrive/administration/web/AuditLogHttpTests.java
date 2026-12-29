package com.edudrive.administration.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class AuditLogHttpTests extends PostgresTestSupport {
  private static final String PATH = "/api/v1/admin/audit-logs";
  private static final Instant T0 = Instant.parse("2031-03-10T08:00:00Z");

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;

  private final List<UUID> users = new ArrayList<>();
  private final List<UUID> traces = new ArrayList<>();
  private UUID admin, secretary, student;

  private UUID user(UserRole role, String first) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', ?, 'Audit', ?, 'ACTIVE')",
        id, id + "@audit.test", first, role.name());
    users.add(id);
    return id;
  }

  private UUID trace(UUID actor, Instant at, String module, String action, String entityId,
      String oldJson, String newJson) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into audit_logs (id, occurred_at, actor_id, actor_ip, module, action, entity_type,"
            + " entity_id, old_values, new_values) values (?, ?, ?, '10.0.0.7', ?, ?, 'USER', ?,"
            + " cast(? as jsonb), cast(? as jsonb))",
        id, Timestamp.from(at), actor, module, action, entityId, oldJson, newJson);
    traces.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    admin = user(UserRole.ADMIN, "Amina");
    secretary = user(UserRole.SECRETARY, "Sara");
    student = user(UserRole.STUDENT, "Youssef");
  }

  @AfterEach
  void clean() {
    for (UUID t : traces) jdbc.update("delete from audit_logs where id = ?", t);
    for (UUID u : users) {
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role = UserRole.valueOf(
        jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(
        request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private ResultActions searchAs(UUID actor, String... params) throws Exception {
    var request = get(PATH);
    for (int i = 0; i < params.length; i += 2) request.param(params[i], params[i + 1]);
    return as(actor, request);
  }

  // --- Accès réservé à l'admin ---

  @Test
  void onlyTheAdminReadsTheJournal() throws Exception {
    UUID t = trace(secretary, T0, "USERS", "STUDENT_CREATED", "x", null, "{}");
    as(admin, get(PATH)).andExpect(status().isOk());
    as(admin, get(PATH + "/" + t)).andExpect(status().isOk());
    as(admin, get(PATH + "/facets")).andExpect(status().isOk());
    for (UUID other : List.of(secretary, student)) {
      as(other, get(PATH)).andExpect(status().isForbidden());
      as(other, get(PATH + "/" + t)).andExpect(status().isForbidden());
      as(other, get(PATH + "/facets")).andExpect(status().isForbidden());
    }
    mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
  }

  // --- Lecture seule ---

  @Test
  void theApiCannotModifyOrDeleteATrace() throws Exception {
    UUID t = trace(secretary, T0, "USERS", "STUDENT_CREATED", "x", null, "{\"a\":1}");
    String body = "{\"action\":\"FAKE\"}";
    for (var request : List.of(
        post(PATH).contentType("application/json").content(body),
        put(PATH + "/" + t).contentType("application/json").content(body),
        patch(PATH + "/" + t).contentType("application/json").content(body),
        delete(PATH + "/" + t),
        delete(PATH)))
      as(admin, request).andExpect(status().isMethodNotAllowed());

    assertThat(jdbc.queryForObject("select action from audit_logs where id = ?", String.class, t))
        .isEqualTo("STUDENT_CREATED");
    // Un non-admin est arrêté avant même d'atteindre la route.
    as(secretary, delete(PATH + "/" + t)).andExpect(status().isForbidden());
  }

  // --- Recherche ---

  @Test
  void filtersAreCumulativeAndNewestComesFirst() throws Exception {
    UUID oldest = trace(secretary, T0, "USERS", "STUDENT_CREATED", "s1", null, "{}");
    UUID middle = trace(secretary, T0.plusSeconds(60), "PACKAGES", "PACKAGE_ADJUSTED", "p1", "{}", "{}");
    UUID newest = trace(secretary, T0.plusSeconds(120), "USERS", "STUDENT_UPDATED", "s1", "{}", "{}");
    trace(admin, T0.plusSeconds(30), "USERS", "STUDENT_UPDATED", "s1", "{}", "{}");

    searchAs(admin, "actorId", secretary.toString())
        .andExpect(jsonPath("$.total").value(3))
        .andExpect(jsonPath("$.items[0].id").value(newest.toString()))
        .andExpect(jsonPath("$.items[1].id").value(middle.toString()))
        .andExpect(jsonPath("$.items[2].id").value(oldest.toString()));

    searchAs(admin, "actorId", secretary.toString(), "module", "users")
        .andExpect(jsonPath("$.total").value(2));
    searchAs(admin, "actorId", secretary.toString(), "action", "package_adjusted")
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].id").value(middle.toString()));
    searchAs(admin, "entityId", "s1", "action", "STUDENT_UPDATED")
        .andExpect(jsonPath("$.total").value(2));

    // Période : début inclus, fin exclue.
    searchAs(admin, "actorId", secretary.toString(),
            "from", "2031-03-10T09:01:00+01:00", "to", "2031-03-10T08:02:00Z")
        .andExpect(jsonPath("$.total").value(1))
        .andExpect(jsonPath("$.items[0].id").value(middle.toString()));
  }

  @Test
  void tracesOfTheSameInstantKeepTheirWritingOrder() throws Exception {
    var written = new ArrayList<String>();
    for (int i = 0; i < 8; i++)
      written.add(trace(secretary, T0, "USERS", "STUDENT_UPDATED", "s" + i, null, "{}").toString());
    Collections.reverse(written);
    searchAs(admin, "actorId", secretary.toString())
        .andExpect(jsonPath("$.items[*].id").value(written));
  }

  @Test
  void resultsArePaginated() throws Exception {
    for (int i = 0; i < 5; i++)
      trace(secretary, T0.plusSeconds(i), "USERS", "STUDENT_UPDATED", "s" + i, null, "{}");
    searchAs(admin, "actorId", secretary.toString(), "size", "2", "page", "0")
        .andExpect(jsonPath("$.total").value(5))
        .andExpect(jsonPath("$.items.length()").value(2))
        .andExpect(jsonPath("$.items[0].entityId").value("s4"));
    searchAs(admin, "actorId", secretary.toString(), "size", "2", "page", "2")
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].entityId").value("s0"))
        .andExpect(jsonPath("$.page").value(2))
        .andExpect(jsonPath("$.size").value(2));
    searchAs(admin, "size", "101").andExpect(status().isBadRequest());
    searchAs(admin, "size", "0").andExpect(status().isBadRequest());
    searchAs(admin, "page", "-1").andExpect(status().isBadRequest());
  }

  @Test
  void invalidFiltersAreRefused() throws Exception {
    searchAs(admin, "from", "2031-03-10T10:00:00Z", "to", "2031-03-10T10:00:00Z")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
    searchAs(admin, "actorId", "pas-un-uuid").andExpect(status().isBadRequest());
    searchAs(admin, "from", "hier").andExpect(status().isBadRequest());
    // Une valeur malveillante reste une simple valeur de filtre (requête paramétrée).
    searchAs(admin, "module", "USERS' or '1'='1").andExpect(jsonPath("$.total").value(0));
  }

  // --- Détail ---

  @Test
  void detailShowsActorAndValuesAsJson() throws Exception {
    UUID t = trace(secretary, T0, "PACKAGES", "PACKAGE_ADJUSTED", "p1",
        "{\"totalMinutes\":1200}", "{\"totalMinutes\":1320,\"reason\":\"Geste commercial\"}");
    as(admin, get(PATH + "/" + t))
        .andExpect(jsonPath("$.actor.id").value(secretary.toString()))
        .andExpect(jsonPath("$.actor.name").value("Sara Audit"))
        .andExpect(jsonPath("$.actor.role").value("SECRETARY"))
        .andExpect(jsonPath("$.actorIp").value("10.0.0.7"))
        .andExpect(jsonPath("$.oldValues.totalMinutes").value(1200))
        .andExpect(jsonPath("$.newValues.reason").value("Geste commercial"))
        .andExpect(jsonPath("$.occurredAt").value("2031-03-10T08:00:00Z"));
    as(admin, get(PATH + "/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @Test
  void systemTraceHasNoActor() throws Exception {
    UUID t = trace(null, T0, "AUTH", "LOGIN_FAILED", null, null, "{\"reason\":\"UNKNOWN_ACCOUNT\"}");
    as(admin, get(PATH + "/" + t))
        .andExpect(jsonPath("$.actor").doesNotExist())
        .andExpect(jsonPath("$.oldValues").doesNotExist());
  }

  @Test
  void facetsListWhatTheJournalContains() throws Exception {
    trace(secretary, T0, "PACKAGES", "PACKAGE_EXTENDED", "p1", null, "{}");
    as(admin, get(PATH + "/facets"))
        .andExpect(jsonPath("$.modules[?(@ == 'PACKAGES')]").exists())
        .andExpect(jsonPath("$.actions[?(@ == 'PACKAGE_EXTENDED')]").exists())
        .andExpect(jsonPath("$.entityTypes[?(@ == 'USER')]").exists());
  }
}
