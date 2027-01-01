package com.edudrive.users.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.support.FakeCodeSender;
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
@Import({TestDatabaseGuard.class, FakeCodeSender.Config.class})
class AccountManagementHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Guichet123!";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired FakeCodeSender sender;

  private final List<UUID> created = new ArrayList<>();
  private String tag;
  private UUID admin, secretary, instructorB, instructorC;

  private UUID insert(UserRole role, String... categories) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', ?, ?, 'ACTIVE')",
        id,
        id + "@gestion.test",
        tag,
        role.name());
    for (String c : categories)
      jdbc.update(
          "insert into instructor_categories (instructor_id, license_category) values (?, ?)",
          id,
          c);
    created.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    sender.reset();
    // Lettres seulement : sert de nom de famille.
    tag =
        "T"
            + UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                .chars().mapToObj(c -> String.valueOf((char) ('a' + Character.digit(c, 16))))
                .collect(java.util.stream.Collectors.joining());
    admin = insert(UserRole.ADMIN);
    secretary = insert(UserRole.SECRETARY);
    instructorB = insert(UserRole.INSTRUCTOR, "B");
    instructorC = insert(UserRole.INSTRUCTOR, "C");
  }

  @AfterEach
  void clean() {
    for (UUID id : created) {
      jdbc.update(
          "delete from package_holds where student_package_id in"
              + " (select id from student_packages where student_id = ?)",
          id);
      jdbc.update("delete from student_packages where student_id = ?", id);
      jdbc.update(
          "delete from audit_logs where entity_id = ? or actor_id = ?", id.toString(), id);
      jdbc.update("delete from student_profiles where user_id = ?", id);
    }
    for (UUID id : created) jdbc.update("delete from users where id = ?", id);
    jdbc.update("delete from package_offers where name = ?", tag);
  }

  private String token(UUID id) {
    var role =
        UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, id));
    return "Bearer " + jwt.createAccessToken(new AuthenticatedUser(id, role));
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request.header("Authorization", token(actor)));
  }

  private MockHttpServletRequestBuilder withJson(
      MockHttpServletRequestBuilder request, Object body) throws Exception {
    return request.contentType("application/json").content(json.writeValueAsString(body));
  }

  private JsonNode body(ResultActions result) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private Map<String, Object> deskStudent(String email) {
    var body = new HashMap<String, Object>();
    body.put("email", email);
    body.put("firstName", "Yasmine");
    body.put("lastName", tag);
    body.put("licenseCategory", "B");
    return body;
  }

  /** Inscrit l'élève, puis l'active par son lien avec {@link #PASSWORD}. */
  private JsonNode createStudent(UUID actor, Map<String, Object> body) throws Exception {
    var student = createPending(actor, body);
    acceptInvitation();
    return body(as(secretary, get("/api/v1/admin/students/" + student.get("id").asText())));
  }

  private void acceptInvitation() throws Exception {
    mvc.perform(
            post("/api/v1/auth/invitation")
                .contentType("application/x-www-form-urlencoded")
                .param("token", sender.last().linkToken())
                .param("password", PASSWORD)
                .param("confirmation", PASSWORD))
        .andExpect(status().isOk());
  }

  private JsonNode createPending(UUID actor, Map<String, Object> body) throws Exception {
    var result =
        as(actor, withJson(post("/api/v1/admin/students"), body)).andExpect(status().isCreated());
    JsonNode student = body(result);
    created.add(UUID.fromString(student.get("id").asText()));
    return student;
  }

  private String email(String name) {
    return name + "-" + tag.toLowerCase(Locale.ROOT) + "@gestion.test";
  }

  private ResultActions login(String identifier, String password) throws Exception {
    return mvc.perform(
        withJson(post("/api/v1/auth/login"), Map.of("identifier", identifier, "password", password)));
  }

  private List<Map<String, Object>> audit(Object entityId) {
    return jdbc.queryForList(
        "select action, actor_id, old_values::text as old_v, new_values::text as new_v"
            + " from audit_logs where entity_id = ? order by occurred_at, seq",
        entityId.toString());
  }

  // --- Élèves (§3.3.1) ---

  @Test
  void deskStudentWaitsForTheInvitationBeforeLoggingIn() throws Exception {
    var body = deskStudent(email("yasmine").toUpperCase(Locale.ROOT));
    body.put("phone", "06 61 00 " + String.format("%02d %02d", tag.hashCode() & 63, 7));
    body.put("referentInstructorId", instructorB);
    var student = createPending(secretary, body);

    assertThat(student.get("accountStatus").asText()).isEqualTo("PENDING");
    assertThat(student.get("invitedAt").asText()).isNotBlank();
    assertThat(student.get("email").asText()).isEqualTo(email("yasmine"));
    assertThat(student.get("phone").isNull()).isTrue();
    assertThat(student.get("pendingPhone").asText()).startsWith("+2126610");
    assertThat(student.get("referentInstructorId").asText()).isEqualTo(instructorB.toString());
    assertThat(student.toString()).doesNotContain("password", "$2a$");
    login(email("yasmine"), PASSWORD).andExpect(status().isUnauthorized());
    acceptInvitation();
    login(email("yasmine"), PASSWORD).andExpect(status().isOk());

    assertThat(audit(student.get("id").asText()).get(0))
        .containsEntry("action", "STUDENT_CREATED")
        .containsEntry("actor_id", secretary)
        .containsEntry("old_v", null);
  }

  @Test
  void deskStudentIsValidated() throws Exception {
    var noContact = deskStudent(null);
    as(secretary, withJson(post("/api/v1/admin/students"), noContact))
        .andExpect(jsonPath("$.code").value("CONTACT_REQUIRED"));

    var badReferent = deskStudent(email("b"));
    badReferent.put("referentInstructorId", instructorC);
    as(secretary, withJson(post("/api/v1/admin/students"), badReferent))
        .andExpect(jsonPath("$.code").value("INVALID_REFERENT"));
    assertThat(
            jdbc.queryForObject(
                "select count(*) from users where email = ?", Integer.class, email("b")))
        .isZero();

    createStudent(secretary, deskStudent(email("c")));
    as(secretary, withJson(post("/api/v1/admin/students"), deskStudent(email("c"))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONTACT_ALREADY_USED"));
  }

  @Test
  void searchFiltersAndPages() throws Exception {
    var withReferent = deskStudent(email("un"));
    withReferent.put("referentInstructorId", instructorB);
    createStudent(secretary, withReferent);
    createStudent(secretary, deskStudent(email("deux")));
    createStudent(secretary, deskStudent(email("trois")));

    var page =
        body(
            as(secretary, get("/api/v1/admin/students").param("q", tag).param("size", "2"))
                .andExpect(status().isOk()));
    assertThat(page.get("total").asInt()).isEqualTo(3);
    assertThat(page.get("items")).hasSize(2);

    var byReferent =
        body(
            as(
                secretary,
                get("/api/v1/admin/students").param("referentInstructorId", instructorB.toString())));
    assertThat(byReferent.get("items")).hasSize(1);
    assertThat(byReferent.get("items").get(0).get("email").asText()).isEqualTo(email("un"));

    as(secretary, get("/api/v1/admin/students").param("q", "100%_" + tag))
        .andExpect(jsonPath("$.total").value(0));
    as(secretary, get("/api/v1/admin/students").param("size", "500"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void updateUsesTheVersionAndAuditsOldAndNewValues() throws Exception {
    var student = createStudent(secretary, deskStudent(email("maj")));
    String id = student.get("id").asText();
    var change = new HashMap<String, Object>();
    change.put("expectedVersion", student.get("version").asLong());
    change.put("email", email("maj"));
    change.put("firstName", "Yasmina");
    change.put("lastName", tag);
    change.put("licenseCategory", "B");
    change.put("studentStatus", "SUSPENDED");

    var updated =
        body(as(admin, withJson(put("/api/v1/admin/students/" + id), change)).andExpect(status().isOk()));
    assertThat(updated.get("firstName").asText()).isEqualTo("Yasmina");
    assertThat(updated.get("studentStatus").asText()).isEqualTo("SUSPENDED");
    assertThat(updated.get("version").asLong()).isGreaterThan(student.get("version").asLong());

    as(admin, withJson(put("/api/v1/admin/students/" + id), change))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALE_VERSION"));

    var row =
        audit(id).stream().filter(r -> "STUDENT_UPDATED".equals(r.get("action"))).findFirst().orElseThrow();
    assertThat(row.get("old_v").toString()).contains("Yasmine", "ACTIVE").doesNotContain("email");
    assertThat(row.get("new_v").toString()).contains("Yasmina", "SUSPENDED");
  }

  @Test
  void namesFollowTheSameRuleEverywhere() throws Exception {
    var desk = deskStudent(email("anas"));
    desk.put("firstName", "Anas2");
    as(secretary, withJson(post("/api/v1/admin/students"), desk))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_NAME"))
        .andExpect(jsonPath("$.fields.firstName").exists());
    as(admin, withJson(post("/api/v1/admin/staff"),
            Map.of("role", "SECRETARY", "email", email("nom"), "firstName", "Nadia", "lastName", "A")))
        .andExpect(jsonPath("$.code").value("INVALID_NAME"))
        .andExpect(jsonPath("$.fields.lastName").exists());
    as(instructorB, withJson(put("/api/v1/me"),
            Map.of("expectedVersion", 0, "firstName", "@@", "lastName", "Alami")))
        .andExpect(jsonPath("$.code").value("INVALID_NAME"));

    desk.put("firstName", "  Aït-Ben   Haddou ");
    assertThat(createStudent(secretary, desk).get("firstName").asText()).isEqualTo("Aït-Ben Haddou");
  }

  /** Comptes d'avant ces règles : le contact et la catégorie laissés tels quels n'empêchent rien. */
  @Test
  void oldContactAndWithdrawnCategoryDoNotBlockOtherChanges() throws Exception {
    var student = createStudent(secretary, deskStudent(email("ancien")));
    UUID id = UUID.fromString(student.get("id").asText());
    String foreign = "+336" + String.format("%08d", Math.floorMod(id.getLeastSignificantBits(), 100_000_000));
    jdbc.update("update users set phone = ? where id = ?", foreign, id);
    jdbc.update("update license_categories set active = false where code = 'B'");
    try {
      var change = new HashMap<String, Object>();
      change.put("expectedVersion", student.get("version").asLong());
      change.put("email", email("ancien"));
      change.put("phone", foreign);
      change.put("firstName", "Yasmina");
      change.put("lastName", tag);
      change.put("licenseCategory", "B");
      change.put("studentStatus", student.get("studentStatus").asText());
      var saved = body(as(secretary, withJson(put("/api/v1/admin/students/" + id), change)).andExpect(status().isOk()));
      login(foreign, PASSWORD).andExpect(status().isOk());

      change.put("expectedVersion", saved.get("version").asLong());
      change.put("phone", "+33600000000");
      as(secretary, withJson(put("/api/v1/admin/students/" + id), change))
          .andExpect(jsonPath("$.code").value("INVALID_PHONE"))
          .andExpect(jsonPath("$.fields.phone").exists());

      var instructor = body(as(admin, get("/api/v1/admin/staff/" + instructorB)));
      as(admin, withJson(put("/api/v1/admin/staff/" + instructorB + "/categories"),
              Map.of("expectedVersion", instructor.get("version").asLong(), "categories", List.of("A", "B"))))
          .andExpect(status().isOk());
    } finally {
      jdbc.update("update license_categories set active = true where code = 'B'");
    }
  }

  @Test
  void searchParametersAreBounded() throws Exception {
    as(secretary, get("/api/v1/admin/students").param("page", "2000000000")).andExpect(status().isBadRequest());
    as(secretary, get("/api/v1/admin/students").param("q", "x".repeat(101))).andExpect(status().isBadRequest());
    as(admin, get("/api/v1/admin/audit-logs").param("from", "2027-01-02T00:00:00Z").param("to", "2027-01-01T00:00:00Z"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PERIOD"));
  }

  @Test
  void referentMustTeachTheStudentsCategory() throws Exception {
    String id = createStudent(secretary, deskStudent(email("ref"))).get("id").asText();
    String path = "/api/v1/admin/students/" + id + "/referent";

    as(secretary, withJson(put(path), Map.of("instructorId", instructorC)))
        .andExpect(jsonPath("$.code").value("INVALID_REFERENT"));
    as(secretary, withJson(put(path), Map.of("instructorId", instructorB)))
        .andExpect(jsonPath("$.referentInstructorId").value(instructorB.toString()));
    as(secretary, withJson(put(path), new HashMap<>()))
        .andExpect(jsonPath("$.referentInstructorId").doesNotExist());
    assertThat(audit(id)).extracting(r -> r.get("action")).contains("REFERENT_CHANGED");
  }

  /** L'application avertit ensuite : le serveur garde le référent, mais ne le réaffecterait pas. */
  @Test
  void categoryChangeKeepsTheReferentWhoMustThenBeReplaced() throws Exception {
    var created = createStudent(secretary, deskStudent(email("refcat")));
    String path = "/api/v1/admin/students/" + created.get("id").asText();
    var before = body(as(secretary, withJson(put(path + "/referent"), Map.of("instructorId", instructorB))));
    var change = new HashMap<String, Object>();
    change.put("expectedVersion", before.get("version").asLong());
    change.put("email", email("refcat"));
    change.put("firstName", "Salma");
    change.put("lastName", "Berrada");
    change.put("licenseCategory", "C");
    change.put("studentStatus", "ACTIVE");
    as(secretary, withJson(put(path), change))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.licenseCategory").value("C"))
        .andExpect(jsonPath("$.referentInstructorId").value(instructorB.toString()));
    // Ce que l'écran compare : les catégories du moniteur, lisibles par le secrétariat.
    var teaches = body(as(secretary, get("/api/v1/admin/staff/" + instructorB))).get("categories");
    assertThat(teaches.toString()).doesNotContain("\"C\"");

    for (UUID actor : List.of(secretary, admin)) {
      as(actor, withJson(put(path + "/referent"), Map.of("instructorId", instructorB)))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("INVALID_REFERENT"));
      as(actor, withJson(put(path + "/referent"), Map.of("instructorId", instructorC)))
          .andExpect(jsonPath("$.referentInstructorId").value(instructorC.toString()));
    }
  }

  @Test
  void studentsAndInstructorsHaveNoAccessToManagement() throws Exception {
    String id = createStudent(secretary, deskStudent(email("acces"))).get("id").asText();
    for (UUID actor : List.of(instructorB, UUID.fromString(id)))
      as(actor, get("/api/v1/admin/students")).andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/admin/students")).andExpect(status().isUnauthorized());
  }

  // --- Personnel (§3.4.2) ---

  @Test
  void onlyTheAdminManagesStaffButTheSecretaryCanReadIt() throws Exception {
    var instructor = new HashMap<String, Object>();
    instructor.put("role", "INSTRUCTOR");
    instructor.put("email", email("moniteur"));
    instructor.put("firstName", "Karim");
    instructor.put("lastName", tag);
    instructor.put("categories", List.of("B", "A"));

    as(secretary, withJson(post("/api/v1/admin/staff"), instructor))
        .andExpect(status().isForbidden());
    var staff =
        body(as(admin, withJson(post("/api/v1/admin/staff"), instructor)).andExpect(status().isCreated()));
    String id = staff.get("id").asText();
    created.add(UUID.fromString(id));
    assertThat(staff.get("categories").toString()).isEqualTo("[\"A\",\"B\"]");

    as(secretary, get("/api/v1/admin/staff").param("role", "INSTRUCTOR").param("q", tag))
        .andExpect(jsonPath("$.total").value(3));
    var categories =
        Map.of("expectedVersion", staff.get("version").asLong(), "categories", List.of("C"));
    as(secretary, withJson(put("/api/v1/admin/staff/" + id + "/categories"), categories))
        .andExpect(status().isForbidden());
    as(admin, withJson(put("/api/v1/admin/staff/" + id + "/categories"), categories))
        .andExpect(jsonPath("$.categories[0]").value("C"));
    assertThat(audit(id)).extracting(r -> r.get("action"))
        .containsExactly("STAFF_CREATED", "INVITATION_SENT", "CATEGORIES_CHANGED");
  }

  @Test
  void staffCreationRejectsWrongRoleAndCategories() throws Exception {
    var secretaryWithCategory = new HashMap<String, Object>();
    secretaryWithCategory.put("role", "SECRETARY");
    secretaryWithCategory.put("email", email("sec"));
    secretaryWithCategory.put("firstName", "Nadia");
    secretaryWithCategory.put("lastName", tag);
    secretaryWithCategory.put("categories", List.of("B"));
    as(admin, withJson(post("/api/v1/admin/staff"), secretaryWithCategory))
        .andExpect(jsonPath("$.code").value("NOT_AN_INSTRUCTOR"));
    secretaryWithCategory.put("role", "STUDENT");
    as(admin, withJson(post("/api/v1/admin/staff"), secretaryWithCategory))
        .andExpect(jsonPath("$.code").value("INVALID_ROLE"));
  }

  // --- Statut des comptes (§3.4.1) ---

  @Test
  void disablingCutsAccessImmediatelyAndClosesSessions() throws Exception {
    String id = createStudent(secretary, deskStudent(email("off"))).get("id").asText();
    UUID student = UUID.fromString(id);
    String refresh = body(login(email("off"), PASSWORD)).get("refreshToken").asText();
    String access = token(student);

    as(secretary, withJson(put("/api/v1/admin/accounts/" + id + "/status"), Map.of("status", "DISABLED")))
        .andExpect(status().isForbidden());
    as(admin, withJson(put("/api/v1/admin/accounts/" + id + "/status"), Map.of("status", "DISABLED")))
        .andExpect(status().isNoContent());

    mvc.perform(get("/api/v1/me").header("Authorization", access))
        .andExpect(status().isUnauthorized());
    mvc.perform(withJson(post("/api/v1/auth/refresh"), Map.of("refreshToken", refresh)))
        .andExpect(status().isUnauthorized());
    login(email("off"), PASSWORD).andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

    as(admin, withJson(put("/api/v1/admin/accounts/" + id + "/status"), Map.of("status", "ACTIVE")))
        .andExpect(status().isNoContent());
    login(email("off"), PASSWORD).andExpect(status().isOk());
    assertThat(audit(id))
        .filteredOn(r -> "ACCOUNT_STATUS_CHANGED".equals(r.get("action")))
        .hasSize(2);
  }

  @Test
  void adminCannotChangeHisOwnStatusNorSetPending() throws Exception {
    as(admin, withJson(put("/api/v1/admin/accounts/" + admin + "/status"), Map.of("status", "DISABLED")))
        .andExpect(jsonPath("$.code").value("SELF_STATUS"));
    as(admin, withJson(put("/api/v1/admin/accounts/" + secretary + "/status"), Map.of("status", "PENDING")))
        .andExpect(jsonPath("$.code").value("INVALID_STATUS"));
  }

  // --- Profil et mot de passe ---

  @Test
  void studentSeesAndRenamesHisProfile() throws Exception {
    var body = deskStudent(email("moi"));
    body.put("referentInstructorId", instructorB);
    UUID me = UUID.fromString(createStudent(secretary, body).get("id").asText());

    var profile =
        body(
            as(me, get("/api/v1/me"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.student.licenseCategory").value("B"))
                .andExpect(jsonPath("$.student.referentInstructorId").value(instructorB.toString())));
    assertThat(profile.toString()).doesNotContain("$2a$");

    var rename =
        Map.of("expectedVersion", profile.get("version").asLong(), "firstName", "Yas", "lastName", tag);
    as(me, withJson(put("/api/v1/me"), rename)).andExpect(jsonPath("$.firstName").value("Yas"));
    as(me, withJson(put("/api/v1/me"), rename)).andExpect(status().isConflict());
    as(instructorB, get("/api/v1/me")).andExpect(jsonPath("$.student").doesNotExist());
  }

  /** Numéro propre à ce test : « 06 » et huit chiffres. */
  private String localPhone() {
    return "06" + String.format("%08d", Math.floorMod(UUID.randomUUID().hashCode(), 100_000_000));
  }

  private Map<String, Object> profileChange(JsonNode profile, String phone, String category) {
    var change = new HashMap<String, Object>();
    change.put("expectedVersion", profile.get("version").asLong());
    change.put("firstName", "Yasmine");
    change.put("lastName", tag);
    change.put("currentPassword", PASSWORD);
    change.put("phone", phone);
    change.put("licenseCategory", category);
    return change;
  }

  @Test
  void studentChangesPhoneAndCategoryBeforeAnyConfirmedLesson() throws Exception {
    UUID me = UUID.fromString(createStudent(secretary, deskStudent(email("profil"))).get("id").asText());
    var profile = body(as(me, get("/api/v1/me")));
    assertThat(profile.at("/student/licenseCategoryLocked").asBoolean(true)).isFalse();

    String phone = localPhone();
    var change = profileChange(profile, phone, "A");
    as(me, withJson(put("/api/v1/me"), change))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.phone").doesNotExist())
        .andExpect(jsonPath("$.pendingPhone").value("+212" + phone.substring(1)))
        .andExpect(jsonPath("$.student.licenseCategory").value("A"))
        .andExpect(jsonPath("$.email").value(email("profil")));
    login(phone, PASSWORD).andExpect(status().isUnauthorized());

    as(me, withJson(put("/api/v1/me"), change))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALE_VERSION"));

    var row =
        audit(me).stream().filter(r -> "PROFILE_UPDATED".equals(r.get("action"))).findFirst().orElseThrow();
    assertThat(row).containsEntry("actor_id", me);
    assertThat(row.get("old_v").toString()).contains("\"licenseCategory\": \"B\"");
    assertThat(row.get("new_v").toString())
        .contains("\"licenseCategory\": \"A\"")
        .doesNotContain("lastName", "phone");
  }

  @Test
  void profileRefusesBadPhoneTakenPhoneAndUnknownCategory() throws Exception {
    String taken = localPhone();
    var other = deskStudent(null);
    other.put("phone", taken);
    createStudent(secretary, other);
    UUID me = UUID.fromString(createStudent(secretary, deskStudent(email("refus"))).get("id").asText());
    var profile = body(as(me, get("/api/v1/me")));

    as(me, withJson(put("/api/v1/me"), profileChange(profile, "06 12", null)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PHONE"));
    as(me, withJson(put("/api/v1/me"), profileChange(profile, "0".repeat(31), null)))
        .andExpect(status().isBadRequest());
    as(me, withJson(put("/api/v1/me"), profileChange(profile, taken, null)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONTACT_ALREADY_USED"));
    as(me, withJson(put("/api/v1/me"), profileChange(profile, null, "Z")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("UNKNOWN_CATEGORY"));
    as(instructorB, withJson(put("/api/v1/me"), profileChange(body(as(instructorB, get("/api/v1/me"))), null, "A")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_A_STUDENT"));
    assertThat(audit(me)).extracting(r -> r.get("action")).doesNotContain("PROFILE_UPDATED");
  }

  @Test
  void categoryIsLockedByAConfirmedLessonButThePhoneIsNot() throws Exception {
    UUID me = UUID.fromString(createStudent(secretary, deskStudent(email("verrou"))).get("id").asText());
    UUID offer = UUID.randomUUID(), pack = UUID.randomUUID();
    jdbc.update(
        "insert into package_offers (id, name, license_category, driving_minutes, validity_days)"
            + " values (?, ?, 'B', 600, 180)",
        offer, tag);
    jdbc.update(
        "insert into student_packages (id, student_id, offer_id, starts_on, expires_on, total_minutes)"
            + " values (?, ?, ?, current_date, current_date + 180, 600)",
        pack, me, offer);
    jdbc.update(
        "insert into package_holds (lesson_id, student_package_id, held_minutes) values (?, ?, 60)",
        UUID.randomUUID(), pack);

    var profile = body(as(me, get("/api/v1/me")));
    assertThat(profile.at("/student/licenseCategoryLocked").asBoolean()).isTrue();
    String phone = localPhone();
    as(me, withJson(put("/api/v1/me"), profileChange(profile, phone, "A")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LICENSE_CATEGORY_LOCKED"));
    // Refus complet : le téléphone envoyé avec la catégorie n'est pas enregistré non plus.
    as(me, get("/api/v1/me")).andExpect(jsonPath("$.pendingPhone").doesNotExist());
    as(me, withJson(put("/api/v1/me"), profileChange(profile, phone, "B"))).andExpect(status().isOk());
  }

  @Test
  void passwordChangeNeedsTheCurrentPasswordAndClosesSessions() throws Exception {
    UUID me = UUID.fromString(createStudent(secretary, deskStudent(email("mdp"))).get("id").asText());
    String refresh = body(login(email("mdp"), PASSWORD)).get("refreshToken").asText();
    String otherDevice = body(login(email("mdp"), PASSWORD)).get("refreshToken").asText();

    as(me, withJson(put("/api/v1/me/password"), Map.of("currentPassword", "Faux1234!", "newPassword", "Nouveau456?")))
        .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
    as(me, withJson(put("/api/v1/me/password"), Map.of("currentPassword", PASSWORD, "newPassword", "faible")))
        .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
    as(me, withJson(put("/api/v1/me/password"), Map.of("currentPassword", PASSWORD, "newPassword", PASSWORD)))
        .andExpect(jsonPath("$.code").value("SAME_PASSWORD"));
    as(me, withJson(put("/api/v1/me/password"), Map.of("currentPassword", PASSWORD, "newPassword", "Nouveau456?")))
        .andExpect(status().isNoContent());

    for (String session : List.of(refresh, otherDevice))
      mvc.perform(withJson(post("/api/v1/auth/refresh"), Map.of("refreshToken", session)))
          .andExpect(status().isUnauthorized());
    login(email("mdp"), PASSWORD).andExpect(status().isUnauthorized());
    login(email("mdp"), "Nouveau456?").andExpect(status().isOk());
    assertThat(audit(me))
        .extracting(r -> r.get("action"))
        .contains("PASSWORD_CHANGE_FAILED", "PASSWORD_CHANGED");
    mvc.perform(withJson(put("/api/v1/me/password"), Map.of("currentPassword", "x", "newPassword", "y")))
        .andExpect(status().isUnauthorized());
  }
}
