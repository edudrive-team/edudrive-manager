package com.edudrive.packages.web;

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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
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
class PackageHttpTests extends PostgresTestSupport {
  private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Africa/Casablanca"));

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;

  private final List<UUID> users = new ArrayList<>();
  private final List<UUID> offers = new ArrayList<>();
  private UUID admin, secretary, student, instructor;
  private UUID offerB;

  private UUID user(UserRole role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Forfait', ?, 'ACTIVE')",
        id,
        id + "@forfait.test",
        role.name());
    if (role == UserRole.STUDENT)
      jdbc.update(
          "insert into student_profiles (user_id, license_category) values (?, 'B')", id);
    users.add(id);
    return id;
  }

  @BeforeEach
  void prepare() throws Exception {
    admin = user(UserRole.ADMIN);
    secretary = user(UserRole.SECRETARY);
    student = user(UserRole.STUDENT);
    instructor = user(UserRole.INSTRUCTOR);
    offerB = id(createOffer("Pack 20 h", "B", 1200, 3, 180).andExpect(status().isCreated()));
  }

  @AfterEach
  void clean() {
    for (UUID u : users) {
      jdbc.update(
          "delete from package_ledger_entries where student_package_id in"
              + " (select id from student_packages where student_id = ?)",
          u);
      jdbc.update("delete from student_packages where student_id = ?", u);
      jdbc.update("delete from student_profiles where user_id = ?", u);
    }
    for (UUID o : offers) jdbc.update("delete from package_offers where id = ?", o);
    for (UUID u : users) {
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private String token(UUID id) {
    var role =
        UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, id));
    return "Bearer " + jwt.createAccessToken(new AuthenticatedUser(id, role));
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request.header("Authorization", token(actor)));
  }

  private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder r, Object body)
      throws Exception {
    return r.contentType("application/json").content(json.writeValueAsString(body));
  }

  private JsonNode body(ResultActions result) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private UUID id(ResultActions result) throws Exception {
    return UUID.fromString(body(result).get("id").asText());
  }

  private ResultActions createOffer(String name, String category, int minutes, int exams, int days)
      throws Exception {
    var result =
        as(
            admin,
            withJson(
                post("/api/v1/admin/package-offers"),
                Map.of(
                    "name", name,
                    "licenseCategory", category,
                    "drivingMinutes", minutes,
                    "mockExams", exams,
                    "validityDays", days,
                    "active", true)));
    if (result.andReturn().getResponse().getStatus() == 201) offers.add(id(result));
    return result;
  }

  private String studentPath() {
    return "/api/v1/admin/students/" + student + "/packages";
  }

  private ResultActions assign(UUID offer) throws Exception {
    return as(secretary, withJson(post(studentPath()), Map.of("offerId", offer)));
  }

  private ResultActions adjust(UUID pkg, int minutes, String reason, UUID key) throws Exception {
    var body = new HashMap<String, Object>();
    body.put("minutes", minutes);
    body.put("reason", reason);
    var request = withJson(post(studentPath() + "/" + pkg + "/adjustments"), body);
    if (key != null) request.header("Idempotency-Key", key);
    return as(secretary, request);
  }

  private List<Map<String, Object>> audit(Object entityId) {
    return jdbc.queryForList(
        "select action, actor_id, old_values::text as old_v, new_values::text as new_v"
            + " from audit_logs where entity_id = ? order by occurred_at, seq",
        entityId.toString());
  }

  // --- Catalogue ---

  @Test
  void onlyTheAdminEditsTheCatalogueButTheSecretaryReadsIt() throws Exception {
    as(secretary, withJson(post("/api/v1/admin/package-offers"), Map.of("name", "x")))
        .andExpect(status().isForbidden());
    as(secretary, get("/api/v1/admin/package-offers")).andExpect(status().isOk());
    as(student, get("/api/v1/admin/package-offers")).andExpect(status().isForbidden());
    createOffer("Pack Z", "Z", 600, 0, 90).andExpect(jsonPath("$.code").value("UNKNOWN_CATEGORY"));
    createOffer("Pack court", "B", 10, 0, 90).andExpect(jsonPath("$.fields.drivingMinutes").exists());
    assertThat(audit(offerB)).extracting(r -> r.get("action")).containsExactly("OFFER_CREATED");
  }

  @Test
  void offerFieldsAreRequiredAndTwoActiveOffersCannotShareAName() throws Exception {
    as(admin, withJson(post("/api/v1/admin/package-offers"),
            Map.of("name", "Sans quantités", "licenseCategory", "B", "active", true)))
        .andExpect(jsonPath("$.fields.drivingMinutes").exists())
        .andExpect(jsonPath("$.fields.mockExams").exists())
        .andExpect(jsonPath("$.fields.validityDays").exists());
    String name = "Pack " + UUID.randomUUID();
    createOffer(name, "B", 600, 0, 90).andExpect(status().isCreated());
    createOffer(" " + name.toUpperCase(), "B", 900, 0, 90)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("OFFER_NAME_TAKEN"))
        .andExpect(jsonPath("$.fields.name").exists());
    createOffer(name, "C", 600, 0, 90).andExpect(status().isCreated());
  }

  @Test
  void anOfferOfAWithdrawnCategoryCanStillBeDeactivated() throws Exception {
    jdbc.update("update license_categories set active = false where code = 'B'");
    try {
      as(admin, withJson(put("/api/v1/admin/package-offers/" + offerB),
              Map.of("name", "Ancien pack", "licenseCategory", "B", "drivingMinutes", 600, "mockExams", 0,
                  "validityDays", 30, "active", false)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.active").value(false));
    } finally {
      jdbc.update("update license_categories set active = true where code = 'B'");
    }
  }

  // --- Attribution ---

  @Test
  void assignmentCopiesTheOfferAndCreditsTheLedger() throws Exception {
    var pkg = body(assign(offerB).andExpect(status().isCreated()));
    assertThat(pkg.get("status").asText()).isEqualTo("ACTIVE");
    assertThat(pkg.get("availableMinutes").asInt()).isEqualTo(1200);
    assertThat(pkg.get("totalMockExams").asInt()).isEqualTo(3);
    assertThat(pkg.get("startsOn").asText()).isEqualTo(TODAY.toString());
    assertThat(pkg.get("expiresOn").asText()).isEqualTo(TODAY.plusDays(179).toString());

    // Changer l'offre ensuite ne touche pas le forfait attribué.
    as(
            admin,
            withJson(
                put("/api/v1/admin/package-offers/" + offerB),
                Map.of(
                    "name", "Pack 20 h",
                    "licenseCategory", "B",
                    "drivingMinutes", 600,
                    "mockExams", 0,
                    "validityDays", 30,
                    "active", true)))
        .andExpect(status().isOk());
    as(student, get("/api/v1/me/package")).andExpect(jsonPath("$.totalMinutes").value(1200));

    as(student, get("/api/v1/me/package/ledger"))
        .andExpect(jsonPath("$[0].type").value("CREDIT"))
        .andExpect(jsonPath("$[0].minutesDelta").value(1200))
        .andExpect(jsonPath("$[0].authorId").value(secretary.toString()));
    assertThat(audit(pkg.get("id").asText()))
        .singleElement()
        .satisfies(r -> assertThat(r.get("action")).isEqualTo("PACKAGE_ASSIGNED"));
  }

  @Test
  void onlyOneActivePackageAtATime() throws Exception {
    UUID first = id(assign(offerB));
    assign(offerB)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACTIVE_PACKAGE_EXISTS"));

    // Expiré : il est clos automatiquement et le nouveau le remplace.
    jdbc.update("update student_packages set starts_on = ?, expires_on = ? where id = ?",
        TODAY.minusDays(40), TODAY.minusDays(1), first);
    UUID second = id(assign(offerB).andExpect(status().isCreated()));
    assertThat(jdbc.queryForObject("select status from student_packages where id = ?", String.class, first))
        .isEqualTo("EXPIRED");
    as(secretary, get(studentPath()))
        .andExpect(jsonPath("$[0].id").value(second.toString()))
        .andExpect(jsonPath("$[1].status").value("EXPIRED"));
  }

  @Test
  void simultaneousAssignmentsCreateOnePackage() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(3);
    List<Integer> statuses;
    try {
      Callable<Integer> attempt = () -> assign(offerB).andReturn().getResponse().getStatus();
      statuses = new ArrayList<>();
      for (var f : pool.invokeAll(Collections.nCopies(3, attempt), 30, TimeUnit.SECONDS))
        statuses.add(f.get());
    } finally {
      pool.shutdownNow();
    }
    assertThat(statuses).containsExactlyInAnyOrder(201, 409, 409);
  }

  @Test
  void assignmentIsChecked() throws Exception {
    UUID offerC = id(createOffer("Pack poids lourd", "C", 1800, 0, 365));
    assign(offerC).andExpect(jsonPath("$.code").value("OFFER_CATEGORY_MISMATCH"));
    for (var start : Map.of("START_IN_PAST", TODAY.minusDays(1), "START_TOO_FAR", TODAY.plusDays(366)).entrySet())
      as(secretary, withJson(post(studentPath()), Map.of("offerId", offerB, "startsOn", start.getValue())))
          .andExpect(jsonPath("$.code").value(start.getKey()));
    jdbc.update("update package_offers set active = false where id = ?", offerB);
    assign(offerB).andExpect(jsonPath("$.code").value("OFFER_INACTIVE"));
    as(secretary, withJson(post("/api/v1/admin/students/" + instructor + "/packages"), Map.of("offerId", offerC)))
        .andExpect(status().isNotFound());
    as(student, withJson(post(studentPath()), Map.of("offerId", offerB))).andExpect(status().isForbidden());
  }

  // --- Ajustement et prolongation (§3.3.2) ---

  @Test
  void adjustmentNeedsAReasonAndIsTracedInLedgerAndAudit() throws Exception {
    UUID pkg = id(assign(offerB));
    adjust(pkg, 120, "  ", UUID.randomUUID()).andExpect(jsonPath("$.fields.reason").exists());
    // Trois caractères utiles : les espaces ne comptent pas.
    adjust(pkg, 120, "a  ", UUID.randomUUID()).andExpect(jsonPath("$.fields.reason").exists());
    adjust(pkg, 120, "x".repeat(256), UUID.randomUUID()).andExpect(jsonPath("$.fields.reason").exists());
    adjust(pkg, 120, "Geste commercial", null).andExpect(status().isBadRequest());
    adjust(pkg, 0, "Rien", UUID.randomUUID()).andExpect(jsonPath("$.code").value("ZERO_ADJUSTMENT"));

    adjust(pkg, 120, "Geste commercial", UUID.randomUUID())
        .andExpect(jsonPath("$.totalMinutes").value(1320))
        .andExpect(jsonPath("$.availableMinutes").value(1320));
    adjust(pkg, -1400, "Erreur de saisie", UUID.randomUUID())
        .andExpect(jsonPath("$.code").value("ADJUSTMENT_TOO_LARGE"));

    var ledger = jdbc.queryForList(
        "select entry_type, minutes_delta, reason, author_id from package_ledger_entries"
            + " where student_package_id = ? order by created_at", pkg);
    assertThat(ledger).hasSize(2);
    assertThat(ledger.get(1))
        .containsEntry("entry_type", "ADJUST")
        .containsEntry("minutes_delta", 120)
        .containsEntry("reason", "Geste commercial")
        .containsEntry("author_id", secretary);
    var trace = audit(pkg).get(1);
    assertThat(trace.get("action")).isEqualTo("PACKAGE_ADJUSTED");
    assertThat(trace.get("actor_id")).isEqualTo(secretary);
    assertThat(trace.get("old_v").toString()).contains("1200");
    assertThat(trace.get("new_v").toString()).contains("1320", "Geste commercial");
  }

  @Test
  void sameIdempotencyKeyAppliesOnce() throws Exception {
    UUID pkg = id(assign(offerB));
    UUID key = UUID.randomUUID();
    adjust(pkg, 60, "Séance offerte", key).andExpect(jsonPath("$.totalMinutes").value(1260));
    adjust(pkg, 60, "Séance offerte", key).andExpect(jsonPath("$.totalMinutes").value(1260));
    adjust(pkg, 90, "Autre chose", key)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));

    ExecutorService pool = Executors.newFixedThreadPool(2);
    UUID parallelKey = UUID.randomUUID();
    try {
      Callable<Integer> attempt =
          () -> adjust(pkg, 30, "Double clic", parallelKey).andReturn().getResponse().getStatus();
      for (var f : pool.invokeAll(List.of(attempt, attempt), 30, TimeUnit.SECONDS))
        assertThat(f.get()).isEqualTo(200);
    } finally {
      pool.shutdownNow();
    }
    as(student, get("/api/v1/me/package")).andExpect(jsonPath("$.totalMinutes").value(1290));
  }

  @Test
  void extensionRevivesAnExpiredPackageWithAReason() throws Exception {
    UUID pkg = id(assign(offerB));
    jdbc.update("update student_packages set starts_on = ?, expires_on = ? where id = ?",
        TODAY.minusDays(40), TODAY.minusDays(2), pkg);
    as(student, get("/api/v1/me/package")).andExpect(jsonPath("$.status").value("EXPIRED"));

    String path = studentPath() + "/" + pkg + "/extensions";
    as(secretary, withJson(post(path), Map.of("newExpiresOn", TODAY.minusDays(5).toString(), "reason", "Retard")))
        .andExpect(jsonPath("$.code").value("INVALID_EXTENSION"));
    as(secretary, withJson(post(path), Map.of("newExpiresOn", TODAY.plusDays(60).toString(), "reason", "Arrêt maladie")))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.expiresOn").value(TODAY.plusDays(60).toString()));
    assertThat(audit(pkg).get(1).get("new_v").toString()).contains("Arrêt maladie");
  }

  @Test
  void packagesOfAnotherStudentCannotBeTouched() throws Exception {
    UUID pkg = id(assign(offerB));
    UUID other = user(UserRole.STUDENT);
    as(secretary, withJson(post("/api/v1/admin/students/" + other + "/packages/" + pkg + "/adjustments"),
            Map.of("minutes", 60, "reason", "Mauvais élève"))
            .header("Idempotency-Key", UUID.randomUUID()))
        .andExpect(status().isNotFound());
  }

  // --- Alertes (§3.1.5) et suivi global ---

  @Test
  void studentSeesAlertsAndSecretaryCanFilterThem() throws Exception {
    UUID pkg = id(assign(offerB));
    as(student, get("/api/v1/me/package")).andExpect(jsonPath("$.alerts").isEmpty());

    jdbc.update("update student_packages set consumed_minutes = 1100 where id = ?", pkg);
    as(student, get("/api/v1/me/package"))
        .andExpect(jsonPath("$.availableMinutes").value(100))
        .andExpect(jsonPath("$.alerts[0]").value("LOW_BALANCE"));

    jdbc.update(
        "update student_packages set consumed_minutes = 0, expires_on = ? where id = ?",
        TODAY.plusDays(5), pkg);
    as(student, get("/api/v1/me/package")).andExpect(jsonPath("$.alerts[0]").value("EXPIRING_SOON"));

    var expiring = body(as(secretary, get("/api/v1/admin/packages").param("alert", "EXPIRING_SOON").param("size", "100")));
    assertThat(expiring.get("items").findValuesAsText("studentId")).contains(student.toString());
    var low = body(as(secretary, get("/api/v1/admin/packages").param("alert", "LOW_BALANCE").param("size", "100")));
    assertThat(low.get("items").findValuesAsText("studentId")).doesNotContain(student.toString());
  }

  /** Écran « Suivi des forfaits » du secrétariat : un filtre par alerte, des pages sans doublon. */
  @Test
  void overviewFiltersByAlertWithPagesForTheBackOfficeOnly() throws Exception {
    UUID exhausted = id(assign(offerB));
    jdbc.update("update student_packages set consumed_minutes = total_minutes where id = ?", exhausted);
    student = user(UserRole.STUDENT);
    UUID expired = id(assign(offerB));
    jdbc.update(
        "update student_packages set starts_on = ?, expires_on = ? where id = ?",
        TODAY.minusDays(40), TODAY.minusDays(1), expired);

    for (UUID actor : List.of(secretary, admin)) {
      assertThat(overview(actor, "EXHAUSTED")).contains(exhausted.toString()).doesNotContain(expired.toString());
      assertThat(overview(actor, "EXPIRED")).contains(expired.toString()).doesNotContain(exhausted.toString());
    }
    as(secretary, get("/api/v1/admin/packages").param("alert", "INCONNUE")).andExpect(status().isBadRequest());
    for (UUID actor : List.of(student, instructor))
      as(actor, get("/api/v1/admin/packages")).andExpect(status().isForbidden());
  }

  /** Identifiants de tous les forfaits d'un filtre, lus un par un comme le ferait un défilement. */
  private List<String> overview(UUID actor, String alert) throws Exception {
    var ids = new ArrayList<String>();
    long total;
    do {
      var page =
          body(
              as(actor, get("/api/v1/admin/packages").param("alert", alert)
                  .param("page", String.valueOf(ids.size())).param("size", "1")));
      total = page.get("total").asLong();
      assertThat(page.get("items")).hasSize(1);
      assertThat(page.at("/items/0/pkg/alerts").toString()).contains(alert);
      ids.add(page.at("/items/0/pkg/id").asText());
    } while (ids.size() < total);
    assertThat(ids).doesNotHaveDuplicates();
    return ids;
  }

  @Test
  void studentWithoutPackageGets404() throws Exception {
    as(student, get("/api/v1/me/package"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NO_PACKAGE"));
    as(student, get("/api/v1/me/package/ledger")).andExpect(jsonPath("$").isEmpty());
  }
}
