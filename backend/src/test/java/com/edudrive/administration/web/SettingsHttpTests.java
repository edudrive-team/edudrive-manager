package com.edudrive.administration.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class SettingsHttpTests extends PostgresTestSupport {
  private static final String PATH = "/api/v1/admin/settings";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired ObjectMapper json;

  private final List<UUID> users = new ArrayList<>();
  private UUID admin, secretary, student;
  private Map<String, Object> original;

  private UUID user(UserRole role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Config', ?, 'ACTIVE')",
        id, id + "@config.test", role.name());
    users.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    admin = user(UserRole.ADMIN);
    secretary = user(UserRole.SECRETARY);
    student = user(UserRole.STUDENT);
    original = jdbc.queryForMap(
        "select name, address, phone, email, opening_hours::text as oh, required_documents::text as rd,"
            + " low_balance_minutes, expiring_within_days from school_settings");
  }

  @AfterEach
  void restore() {
    jdbc.update(
        "update school_settings set name = ?, address = ?, phone = ?, email = ?,"
            + " opening_hours = cast(? as jsonb), required_documents = cast(? as jsonb),"
            + " low_balance_minutes = ?, expiring_within_days = ?, updated_by = null",
        original.get("name"), original.get("address"), original.get("phone"), original.get("email"),
        original.get("oh"), original.get("rd"), original.get("low_balance_minutes"),
        original.get("expiring_within_days"));
    for (UUID u : users) {
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role = UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(
        request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private JsonNode current() throws Exception {
    return json.readTree(as(admin, get(PATH)).andReturn().getResponse().getContentAsString());
  }

  /** Corps PUT : la configuration actuelle, modifiée par change. */
  private Map<String, Object> input(java.util.function.Consumer<Map<String, Object>> change) throws Exception {
    var now = current();
    var body = new LinkedHashMap<String, Object>();
    body.put("name", now.get("name").asText());
    body.put("address", now.get("address").isNull() ? null : now.get("address").asText());
    body.put("phone", now.get("phone").isNull() ? null : now.get("phone").asText());
    body.put("email", now.get("email").isNull() ? null : now.get("email").asText());
    body.put("openingHours", json.convertValue(now.get("openingHours"), Map.class));
    var required = new ArrayList<String>();
    now.get("documentTypes").forEach(t -> { if (t.get("required").asBoolean()) required.add(t.get("code").asText()); });
    body.put("requiredDocuments", required);
    body.put("lowBalanceMinutes", now.get("lowBalanceMinutes").asInt());
    body.put("expiringWithinDays", now.get("expiringWithinDays").asInt());
    body.put("expectedVersion", now.get("version").asLong());
    change.accept(body);
    return body;
  }

  private ResultActions put(UUID actor, Map<String, Object> body) throws Exception {
    return as(actor, org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(PATH)
        .contentType("application/json").content(json.writeValueAsString(body)));
  }

  @Test
  void defaultsComeFromTheMigration() throws Exception {
    as(secretary, get(PATH))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lowBalanceMinutes").value(120))
        .andExpect(jsonPath("$.expiringWithinDays").value(14))
        .andExpect(jsonPath("$.openingHours.MONDAY[0].opens").value("08:00:00"))
        .andExpect(jsonPath("$.openingHours.SUNDAY").isEmpty())
        .andExpect(jsonPath("$.documentTypes[?(@.code == 'MEDICAL_CERTIFICATE')].canExpire").value(true))
        .andExpect(jsonPath("$.documentTypes[?(@.code == 'OTHER')].required").value(false))
        .andExpect(jsonPath("$.documentTypes[?(@.required == true)].code").value(
            org.hamcrest.Matchers.containsInAnyOrder(
                "NATIONAL_ID", "ID_PHOTO", "MEDICAL_CERTIFICATE", "PROOF_OF_ADDRESS")));
  }

  @Test
  void accessRules() throws Exception {
    mvc.perform(get("/api/v1/school"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").exists())
        .andExpect(jsonPath("$.lowBalanceMinutes").doesNotExist())
        .andExpect(jsonPath("$.version").doesNotExist());
    mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    as(student, get(PATH)).andExpect(status().isForbidden());
    as(secretary, get(PATH)).andExpect(status().isOk());
    put(secretary, input(b -> b.put("name", "Pirate"))).andExpect(status().isForbidden());
    put(student, input(b -> b.put("name", "Pirate"))).andExpect(status().isForbidden());
  }

  @Test
  void adminUpdatesAndOnlyChangedFieldsAreAudited() throws Exception {
    long version = current().get("version").asLong();
    put(admin, input(b -> {
          b.put("name", "Auto-école Atlas");
          b.put("phone", "05 22 11 22 33");
          b.put("email", "Contact@Atlas.MA");
          b.put("lowBalanceMinutes", 90);
          b.put("openingHours", Map.of("MONDAY", List.of(
              Map.of("opens", "08:30", "closes", "12:00"), Map.of("opens", "14:00", "closes", "18:30")))); }))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Auto-école Atlas"))
        .andExpect(jsonPath("$.phone").value("+212522112233"))
        .andExpect(jsonPath("$.email").value("contact@atlas.ma"))
        .andExpect(jsonPath("$.openingHours.MONDAY.length()").value(2))
        .andExpect(jsonPath("$.openingHours.TUESDAY").isEmpty())
        .andExpect(jsonPath("$.updatedBy").value(admin.toString()))
        .andExpect(jsonPath("$.version").value(version + 1));

    var trace = jdbc.queryForMap(
        "select action, entity_type, old_values::text as o, new_values::text as n from audit_logs where actor_id = ?",
        admin);
    assertThat(trace.get("action")).isEqualTo("SETTINGS_UPDATED");
    var before = json.readTree((String) trace.get("o"));
    var after = json.readTree((String) trace.get("n"));
    assertThat(after.get("lowBalanceMinutes").asInt()).isEqualTo(90);
    assertThat(before.get("lowBalanceMinutes").asInt()).isEqualTo(120);
    assertThat(after.has("expiringWithinDays")).isFalse(); // inchangé : absent de la trace
    assertThat(after.has("requiredDocuments")).isFalse();
  }

  @Test
  void savingWithoutChangeCreatesNoVersionNorTrace() throws Exception {
    long version = current().get("version").asLong();
    put(admin, input(b -> {})).andExpect(jsonPath("$.version").value(version));
    assertThat(jdbc.queryForObject("select count(*) from audit_logs where actor_id = ?", Long.class, admin)).isZero();
  }

  @Test
  void aStaleVersionIsRefused() throws Exception {
    var first = input(b -> b.put("name", "Première"));
    var second = input(b -> b.put("name", "Seconde"));
    put(admin, first).andExpect(status().isOk());
    put(admin, second)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    assertThat(current().get("name").asText()).isEqualTo("Première");
  }

  @Test
  void invalidValuesAreRefused() throws Exception {
    put(admin, input(b -> b.put("openingHours", Map.of("MONDAY", List.of(Map.of("opens", "18:00", "closes", "08:00"))))))
        .andExpect(jsonPath("$.code").value("INVALID_OPENING_HOURS"));
    put(admin, input(b -> b.put("requiredDocuments", List.of("NATIONAL_ID", "OTHER"))))
        .andExpect(jsonPath("$.code").value("INVALID_REQUIRED_DOCUMENT"));
    put(admin, input(b -> b.put("requiredDocuments", List.of("PASSPORT")))).andExpect(status().isBadRequest());
    put(admin, input(b -> b.put("phone", "12"))).andExpect(jsonPath("$.code").value("INVALID_PHONE"));
    put(admin, input(b -> b.put("email", "pas-un-email"))).andExpect(jsonPath("$.code").value("INVALID_EMAIL"));
    put(admin, input(b -> b.put("lowBalanceMinutes", -1))).andExpect(jsonPath("$.fields.lowBalanceMinutes").exists());
    put(admin, input(b -> b.put("name", " "))).andExpect(jsonPath("$.fields.name").exists());
    put(admin, input(b -> b.remove("expectedVersion"))).andExpect(jsonPath("$.fields.expectedVersion").exists());
    assertThat(jdbc.queryForObject("select count(*) from audit_logs where actor_id = ?", Long.class, admin)).isZero();
  }
}
