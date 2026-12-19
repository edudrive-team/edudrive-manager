package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.model.Base32;
import com.edudrive.auth.domain.model.Totp;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les données de démo (database/fixtures/m1_demo_data.sql) se chargent, se rejouent et permettent
 * vraiment de se connecter. Tout est annulé à la fin du test (transaction).
 */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
@Transactional
class DemoFixtureTests extends PostgresTestSupport {
  private static final Path FIXTURE = Path.of("../database/fixtures/m1_demo_data.sql");
  private static final String PASSWORD = "Demo2026!";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired JwtService jwt;

  private void load() throws Exception {
    jdbc.execute(Files.readString(FIXTURE, StandardCharsets.UTF_8)); // pgjdbc gère les blocs $$
  }

  private ResultActions login(String identifier) throws Exception {
    return mvc.perform(post("/api/v1/auth/login").contentType("application/json")
        .content(json.writeValueAsString(Map.of("identifier", identifier, "password", PASSWORD))));
  }

  private JsonNode body(ResultActions r) throws Exception {
    return json.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private JsonNode myPackage(String studentId) throws Exception {
    String token = jwt.createAccessToken(new AuthenticatedUser(UUID.fromString(studentId), UserRole.STUDENT));
    return body(mvc.perform(get("/api/v1/me/package").header("Authorization", "Bearer " + token)).andExpect(status().isOk()));
  }

  @Test
  void refusedUnlessExplicitlyAllowed() {
    assertThatThrownBy(this::load).hasMessageContaining("edudrive.allow_demo");
  }

  @Test
  void loadsTwiceAndTheDemoAccountsReallyWork() throws Exception {
    jdbc.execute("select set_config('edudrive.allow_demo', 'on', true)");
    load();
    load(); // rejouable
    assertThat(jdbc.queryForObject("select count(*) from users where id::text like 'd1000000-%'", Integer.class)).isEqualTo(9);

    // Registre cohérent : somme des mouvements = solde disponible, pour chaque forfait de démo.
    assertThat(jdbc.queryForObject(
        "select count(*) from student_packages p where p.id::text like 'd3000000-%' and"
            + " p.total_minutes - p.held_minutes - p.consumed_minutes <>"
            + " (select coalesce(sum(minutes_delta), 0) from package_ledger_entries e where e.student_package_id = p.id)",
        Integer.class)).isZero();

    assertThat(body(login("secretariat@edudrive.demo").andExpect(status().isOk())).get("accessToken").asText()).isNotBlank();
    assertThat(body(login("+212612345678").andExpect(status().isOk())).at("/user/firstName").asText()).isEqualTo("Omar");

    // Admin : TOTP avec le secret documenté (déchiffré avec la clé de développement).
    var challenge = body(login("admin@edudrive.demo").andExpect(status().isOk()));
    assertThat(challenge.get("step").asText()).isEqualTo("TOTP");
    String code = Totp.code(Base32.decode("JBSWY3DPEHPK3PXP"), Totp.stepAt(Instant.now()), Totp.DIGITS);
    var session = body(mvc.perform(post("/api/v1/auth/login/totp").contentType("application/json")
            .content(json.writeValueAsString(Map.of("challengeToken", challenge.get("challengeToken").asText(), "code", code))))
        .andExpect(status().isOk()));
    String admin = "Bearer " + session.get("accessToken").asText();
    var erasures = body(mvc.perform(get("/api/v1/admin/erasure-requests").header("Authorization", admin)).andExpect(status().isOk()));
    assertThat(erasures.get("items").findValuesAsText("firstName")).contains("Omar");

    assertThat(body(login("directeur@edudrive.demo")).get("step").asText()).isEqualTo("TOTP_ENROLLMENT");

    // Alertes de forfait prévues pour la démo.
    assertThat(myPackage("d1000000-0000-4000-8000-000000000011").get("availableMinutes").asInt()).isEqualTo(1200);
    assertThat(myPackage("d1000000-0000-4000-8000-000000000012").get("alerts").toString()).contains("LOW_BALANCE");
    assertThat(myPackage("d1000000-0000-4000-8000-000000000013").get("alerts").toString()).contains("EXPIRING_SOON");
  }
}
