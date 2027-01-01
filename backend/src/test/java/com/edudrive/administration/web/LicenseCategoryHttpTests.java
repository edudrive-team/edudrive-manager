package com.edudrive.administration.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.support.FakeCodeSender;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import java.util.UUID;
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
@Import({TestDatabaseGuard.class, FakeCodeSender.Config.class})
class LicenseCategoryHttpTests extends PostgresTestSupport {
  private static final String PUBLIC = "/api/v1/school/license-categories";
  private static final String ADMIN = "/api/v1/admin/license-categories";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired FakeCodeSender sender;

  private UUID admin, secretary;

  @BeforeEach
  void prepare() {
    sender.reset();
    admin = user("ADMIN");
    secretary = user("SECRETARY");
  }

  @AfterEach
  void clean() {
    jdbc.update("update license_categories set active = true where code in ('A', 'B', 'C', 'D')");
    for (UUID u : new UUID[] {admin, secretary}) {
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private UUID user(String role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Categorie', ?, 'ACTIVE')",
        id, id + "@categorie.test", role);
    return id;
  }

  private ResultActions as(UUID actor, UserRole role, MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(
        request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private ResultActions set(String code, String body) throws Exception {
    return as(admin, UserRole.ADMIN, put(ADMIN + "/" + code).contentType("application/json").content(body));
  }

  @Test
  void thePublicListOnlyShowsOfferedCategories() throws Exception {
    mvc.perform(get(PUBLIC))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.code == 'B')].label").value("Voiture"))
        .andExpect(jsonPath("$[0].active").doesNotExist());
    set("D", "{\"active\":false}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.code == 'D')].active").value(false));
    mvc.perform(get(PUBLIC)).andExpect(jsonPath("$[*].code").value(not(hasItem("D"))));

    var trace =
        jdbc.queryForMap(
            "select action, entity_id, old_values::text as o, new_values::text as n from audit_logs where actor_id = ?",
            admin);
    assertThat(trace).containsEntry("action", "LICENSE_CATEGORY_UPDATED").containsEntry("entity_id", "D");
    assertThat(trace.get("o").toString()).contains("true");
    assertThat(trace.get("n").toString()).contains("false");

    set("D", "{\"active\":false}").andExpect(status().isOk()); // déjà fait : pas de seconde trace
    assertThat(jdbc.queryForObject("select count(*) from audit_logs where actor_id = ?", Long.class, admin)).isOne();
  }

  @Test
  void registrationRefusesACategoryNoLongerOffered() throws Exception {
    set("C", "{\"active\":false}").andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/auth/register")
                .contentType("application/json")
                .content(
                    "{\"identifier\":\"cat-" + UUID.randomUUID() + "@example.test\",\"password\":\"Secret123!\","
                        + "\"firstName\":\"Sara\",\"lastName\":\"Alami\",\"licenseCategory\":\"C\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("UNKNOWN_CATEGORY"));
    assertThat(sender.sent).isEmpty();
  }

  @Test
  void onlyTheAdministratorManagesCategories() throws Exception {
    mvc.perform(get(ADMIN)).andExpect(status().isUnauthorized());
    as(secretary, UserRole.SECRETARY, get(ADMIN)).andExpect(status().isForbidden());
    as(secretary, UserRole.SECRETARY, put(ADMIN + "/B").contentType("application/json").content("{\"active\":false}"))
        .andExpect(status().isForbidden());
    as(admin, UserRole.ADMIN, get(ADMIN)).andExpect(jsonPath("$[?(@.code == 'B')].active").value(true));
  }

  @Test
  void invalidChangesAreRefused() throws Exception {
    set("Z", "{\"active\":true}").andExpect(status().isNotFound());
    set("B", "{}").andExpect(status().isBadRequest());
    for (String code : new String[] {"A", "C", "D"}) set(code, "{\"active\":false}").andExpect(status().isOk());
    set("B", "{\"active\":false}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LAST_LICENSE_CATEGORY"));
  }
}
