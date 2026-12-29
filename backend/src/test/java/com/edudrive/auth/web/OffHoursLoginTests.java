package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Vraies connexions : les horaires de l'école sont réglés pour être fermés ou ouverts maintenant. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class OffHoursLoginTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";
  private static final String HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);
  private static final String ALWAYS_CLOSED = "{}";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;

  private final List<UUID> users = new ArrayList<>();
  private String originalHours;

  private UUID user(String role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, 'Test', 'Horaires', ?, 'ACTIVE')",
        id, id + "@horaires.test", HASH, role);
    users.add(id);
    return id;
  }

  /** Ouvert tous les jours, de 00:00 à la toute fin de journée. */
  private static String alwaysOpen() {
    var day = "[{\"opens\":\"00:00\",\"closes\":\"23:59:59.999999999\"}]";
    var sb = new StringJoiner(",", "{", "}");
    for (var d : java.time.DayOfWeek.values()) sb.add("\"" + d + "\":" + day);
    return sb.toString();
  }

  private void hours(String json) {
    jdbc.update("update school_settings set opening_hours = cast(? as jsonb)", json);
  }

  @BeforeEach
  void save() {
    originalHours = jdbc.queryForObject("select opening_hours::text from school_settings", String.class);
  }

  @AfterEach
  void restore() {
    hours(originalHours);
    for (UUID u : users) {
      jdbc.update("delete from refresh_tokens where user_id = ?", u);
      jdbc.update("delete from audit_logs where entity_id = ?", u.toString());
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private ResultActions login(UUID u) throws Exception {
    return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
        .content(json.writeValueAsString(Map.of("identifier", u + "@horaires.test", "password", PASSWORD))));
  }

  private List<String> actions(UUID u) {
    return jdbc.queryForList(
        "select action from audit_logs where entity_id = ? order by occurred_at, seq", String.class, u.toString());
  }

  @Test
  void staffLoginOutsideOpeningHoursIsAllowedAndTracedOncePerLogin() throws Exception {
    hours(ALWAYS_CLOSED);
    UUID secretary = user("SECRETARY");
    var body = json.readTree(login(secretary).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    assertThat(body.get("accessToken").asText()).isNotBlank(); // connexion autorisée

    // Le rafraîchissement du jeton n'est pas une nouvelle connexion.
    mvc.perform(post("/api/v1/auth/refresh").contentType("application/json")
            .content(json.writeValueAsString(Map.of("refreshToken", body.get("refreshToken").asText()))))
        .andExpect(status().isOk());
    assertThat(actions(secretary)).containsExactly("LOGIN_SUCCESS", "OFF_HOURS_ACCESS");

    var trace = jdbc.queryForMap(
        "select actor_id, new_values::text as v from audit_logs where action = 'OFF_HOURS_ACCESS' and entity_id = ?",
        secretary.toString());
    assertThat(trace.get("actor_id")).isEqualTo(secretary);
    assertThat(trace.get("v").toString()).contains("SECRETARY", "localTime");

    login(secretary).andExpect(status().isOk()); // deuxième connexion : deuxième trace
    assertThat(actions(secretary)).filteredOn("OFF_HOURS_ACCESS"::equals).hasSize(2);
  }

  @Test
  void studentsAndFailedLoginsAreNotOffHoursTraced() throws Exception {
    hours(ALWAYS_CLOSED);
    UUID student = user("STUDENT");
    login(student).andExpect(status().isOk());
    assertThat(actions(student)).containsExactly("LOGIN_SUCCESS");

    UUID instructor = user("INSTRUCTOR");
    mvc.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(Map.of("identifier", instructor + "@horaires.test", "password", "Mauvais123!"))))
        .andExpect(status().isUnauthorized());
    assertThat(actions(instructor)).containsExactly("LOGIN_FAILED");
  }

  @Test
  void noTraceDuringOpeningHours() throws Exception {
    hours(alwaysOpen());
    // L'admin passe par le second facteur (MfaHttpTests) : ici un moniteur.
    UUID instructor = user("INSTRUCTOR");
    login(instructor).andExpect(status().isOk());
    assertThat(actions(instructor)).containsExactly("LOGIN_SUCCESS");
  }
}
