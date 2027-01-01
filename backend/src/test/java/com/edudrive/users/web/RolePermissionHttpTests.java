package com.edudrive.users.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserRole;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Droits par rôle (cahier §3.4.1) : effet immédiat, garde-fous et trace. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class RolePermissionHttpTests extends PostgresTestSupport {
  private static final String ROLES = "/api/v1/admin/roles";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired PasswordEncoder passwords;

  @Autowired
  @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
  RequestMappingHandlerMapping mappings;

  private final List<UUID> users = new ArrayList<>();
  private List<Map<String, Object>> original;
  private UUID admin, secretary;

  @BeforeEach
  void prepare() {
    original = jdbc.queryForList("select role, permission from role_permissions");
    admin = user(UserRole.ADMIN, "x");
    secretary = user(UserRole.SECRETARY, "x");
  }

  @AfterEach
  void restore() {
    jdbc.update("delete from role_permissions");
    for (var row : original)
      jdbc.update(
          "insert into role_permissions (role, permission) values (?, ?)", row.get("role"), row.get("permission"));
    for (UUID u : users) {
      jdbc.update("delete from audit_logs where actor_id = ? or entity_id = ?", u, u.toString());
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private UUID user(UserRole role, String hash) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, 'Test', 'Droits', ?, 'ACTIVE')",
        id, id + "@droits.test", hash, role.name());
    users.add(id);
    return id;
  }

  private ResultActions as(UUID id, UserRole role, MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(
        request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(id, role))));
  }

  private ResultActions asSecretary(MockHttpServletRequestBuilder request) throws Exception {
    return as(secretary, UserRole.SECRETARY, request);
  }

  private ResultActions set(String role, String permission, boolean granted) throws Exception {
    return as(
        admin, UserRole.ADMIN,
        put(ROLES + "/" + role + "/permissions/" + permission)
            .contentType("application/json")
            .content("{\"granted\":" + granted + "}"));
  }

  private static MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, String json) {
    return request.contentType("application/json").content(json);
  }

  @Test
  void defaultsAreTheFormerRules() throws Exception {
    as(admin, UserRole.ADMIN, get(ROLES))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.permissions.length()").value(Permission.values().length))
        .andExpect(jsonPath("$.roles[*].role").value(contains("ADMIN", "SECRETARY", "INSTRUCTOR")))
        .andExpect(jsonPath("$.roles[0].permissions.length()").value(Permission.values().length))
        .andExpect(jsonPath("$.roles[0].locked").value(contains("STAFF_MANAGE", "SETTINGS_EDIT")))
        .andExpect(
            jsonPath("$.roles[1].permissions")
                .value(
                    contains(
                        "STUDENT_READ", "STUDENT_MANAGE", "PACKAGE_READ", "PACKAGE_ADJUST", "STAFF_READ",
                        "SETTINGS_READ")))
        .andExpect(jsonPath("$.roles[2].permissions.length()").value(0));

    for (String open : List.of("students", "packages", "staff", "package-offers", "settings"))
      asSecretary(get("/api/v1/admin/" + open)).andExpect(status().isOk());
    for (String closed : List.of("audit-logs", "erasure-requests", "license-categories", "roles"))
      asSecretary(get("/api/v1/admin/" + closed)).andExpect(status().isForbidden());
  }

  /** Aucune route d'administration oubliée : sans droit, le secrétariat n'en ouvre plus une seule. */
  @Test
  void everyAdminRouteNeedsAPermission() throws Exception {
    jdbc.update("delete from role_permissions where role = 'SECRETARY'");
    int checked = 0;
    for (var mapping : mappings.getHandlerMethods().keySet())
      for (String pattern : mapping.getPatternValues()) {
        if (!pattern.startsWith("/api/v1/admin/")) continue;
        String path = pattern.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
        for (var method : mapping.getMethodsCondition().getMethods()) {
          int status =
              asSecretary(request(HttpMethod.valueOf(method.name()), path)).andReturn().getResponse().getStatus();
          assertThat(status).as(method + " " + pattern).isEqualTo(403);
          checked++;
        }
      }
    assertThat(checked).isGreaterThan(30);
  }

  @Test
  void aRemovedPermissionIsRefusedAtOnceAndCanBeGivenBack() throws Exception {
    String students = "/api/v1/admin/students", packages = students + "/" + UUID.randomUUID() + "/packages";
    asSecretary(body(post(packages), "{}")).andExpect(status().isBadRequest()); // autorisé, corps invalide

    set("SECRETARY", "PACKAGE_ADJUST", false)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.roles[1].permissions").value(not(hasItem("PACKAGE_ADJUST"))));
    asSecretary(body(post(packages), "{}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    asSecretary(get("/api/v1/admin/packages")).andExpect(status().isOk()); // PACKAGE_READ reste

    set("SECRETARY", "STUDENT_MANAGE", false).andExpect(status().isOk());
    asSecretary(body(post(students), "{}")).andExpect(status().isForbidden());
    asSecretary(get(students)).andExpect(status().isOk());

    set("SECRETARY", "PACKAGE_ADJUST", true).andExpect(status().isOk());
    asSecretary(body(post(packages), "{}")).andExpect(status().isBadRequest());
  }

  @Test
  void anAdministratorCanLoseARightToo() throws Exception {
    set("ADMIN", "AUDIT_READ", false).andExpect(status().isOk());
    as(admin, UserRole.ADMIN, get("/api/v1/admin/audit-logs")).andExpect(status().isForbidden());
    set("ADMIN", "AUDIT_READ", true).andExpect(status().isOk());
    as(admin, UserRole.ADMIN, get("/api/v1/admin/audit-logs")).andExpect(status().isOk());
  }

  @Test
  void administratorsAlwaysKeepStaffAndSettings() throws Exception {
    for (String locked : List.of("STAFF_MANAGE", "SETTINGS_EDIT")) {
      set("ADMIN", locked, false)
          .andExpect(status().isConflict())
          .andExpect(jsonPath("$.code").value("PERMISSION_LOCKED"));
      assertThat(granted("ADMIN", locked)).isTrue();
    }
    // Le verrou ne vise que l'administrateur.
    set("SECRETARY", "STAFF_MANAGE", true).andExpect(status().isOk());
    set("SECRETARY", "STAFF_MANAGE", false).andExpect(status().isOk());
  }

  @Test
  void studentsNeverGetAdministrationRights() throws Exception {
    set("STUDENT", "STUDENT_READ", true)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ROLE_NOT_CONFIGURABLE"));
    set("SECRETARY", "TOUT_FAIRE", true).andExpect(status().isBadRequest());
    as(admin, UserRole.ADMIN, body(put(ROLES + "/SECRETARY/permissions/AUDIT_READ"), "{}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void eachChangeIsTracedWithBeforeAndAfter() throws Exception {
    set("INSTRUCTOR", "STUDENT_READ", true).andExpect(status().isOk());
    set("INSTRUCTOR", "STUDENT_READ", true).andExpect(status().isOk()); // déjà accordé : pas de trace
    var traces =
        jdbc.queryForList(
            "select action, entity_type, entity_id, old_values::text as avant, new_values::text as apres"
                + " from audit_logs where actor_id = ?",
            admin);
    assertThat(traces).hasSize(1);
    assertThat(traces.get(0))
        .containsEntry("action", "ROLE_PERMISSION_CHANGED")
        .containsEntry("entity_type", "ROLE")
        .containsEntry("entity_id", "INSTRUCTOR")
        .containsEntry("avant", "{\"STUDENT_READ\": false}")
        .containsEntry("apres", "{\"STUDENT_READ\": true}");
  }

  /** Tous les droits ne font pas un administrateur. */
  @Test
  void otherRolesCannotEscalateToAdministrator() throws Exception {
    for (var p : Permission.values()) set("SECRETARY", p.name(), true).andExpect(status().isOk());
    asSecretary(get(ROLES)).andExpect(status().isForbidden());
    asSecretary(body(put(ROLES + "/SECRETARY/permissions/AUDIT_READ"), "{\"granted\":true}"))
        .andExpect(status().isForbidden());

    asSecretary(
            body(
                post("/api/v1/admin/staff"),
                "{\"role\":\"ADMIN\",\"email\":\"pirate@droits.test\",\"firstName\":\"A\",\"lastName\":\"B\","
                    + "\"initialPassword\":\"Secret123!\",\"categories\":[]}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ADMIN_ACCOUNT_PROTECTED"));
    asSecretary(
            body(
                put("/api/v1/admin/staff/" + admin),
                "{\"firstName\":\"A\",\"lastName\":\"B\",\"email\":\"pirate@droits.test\",\"expectedVersion\":0}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ADMIN_ACCOUNT_PROTECTED"));
    asSecretary(body(put("/api/v1/admin/accounts/" + admin + "/status"), "{\"status\":\"DISABLED\"}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ADMIN_ACCOUNT_PROTECTED"));
    asSecretary(post("/api/v1/admin/accounts/" + admin + "/totp/reset")).andExpect(status().isForbidden());
    assertThat(jdbc.queryForObject("select status from users where id = ?", String.class, admin)).isEqualTo("ACTIVE");
  }

  /** L'application affiche ses menus d'après ces droits. */
  @Test
  void theSessionListsTheRightsOfTheRole() throws Exception {
    UUID id = user(UserRole.SECRETARY, passwords.encode("Secret123!"));
    set("SECRETARY", "AUDIT_READ", true).andExpect(status().isOk());
    mvc.perform(
            body(
                post("/api/v1/auth/login"),
                "{\"identifier\":\"" + id + "@droits.test\",\"password\":\"Secret123!\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.permissions").value(hasItem("AUDIT_READ")))
        .andExpect(jsonPath("$.user.permissions.length()").value(7));
  }

  private boolean granted(String role, String permission) {
    return jdbc.queryForObject(
        "select exists(select 1 from role_permissions where role = ? and permission = ?)",
        Boolean.class, role, permission);
  }
}
