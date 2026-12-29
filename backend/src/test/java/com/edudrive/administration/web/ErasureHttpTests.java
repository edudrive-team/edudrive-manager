package com.edudrive.administration.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Demande par l'élève, validation par l'admin, anonymisation dans tous les domaines. */
@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
      "edudrive.storage.local.root=${java.io.tmpdir}/edudrive-test-uploads"
    })
@AutoConfigureMockMvc
@Import({TestDatabaseGuard.class, ErasureHttpTests.OtherDomain.class})
class ErasureHttpTests extends PostgresTestSupport {
  static final byte[] PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes();
  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

  /** Faux domaine d'un autre membre : empêchements, panne, et trace de l'appel à erase. */
  static final Map<UUID, String> BLOCKED = new ConcurrentHashMap<>();
  static final Set<UUID> FAILING = ConcurrentHashMap.newKeySet();
  static final Map<UUID, UUID> ERASED = new ConcurrentHashMap<>();

  @TestConfiguration
  static class OtherDomain {
    @Bean
    PersonalDataContributor lessonsLikeContributor() {
      return new PersonalDataContributor() {
        public String domain() {
          return "TEST_LESSONS";
        }

        public Map<String, Object> export(UUID userId) {
          return Map.of();
        }

        public List<String> erasureBlockers(UUID userId) {
          return BLOCKED.containsKey(userId) ? List.of(BLOCKED.get(userId)) : List.of();
        }

        public void erase(UUID userId, UUID requestId) {
          if (FAILING.contains(userId)) throw new IllegalStateException("panne simulée");
          ERASED.put(userId, requestId);
        }
      };
    }
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired ObjectMapper json;

  @Value("${java.io.tmpdir}/edudrive-test-uploads")
  Path storageRoot;

  private final List<UUID> users = new ArrayList<>();
  private UUID student, admin, secretary, instructor, offer;

  private UUID user(UserRole role, String first, String last) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, phone, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, 'x', ?, ?, ?, 'ACTIVE')",
        id, id + "@effacement.test",
        "+2127" + String.format("%08d", new Random().nextInt(100_000_000)), first, last, role.name());
    if (role == UserRole.STUDENT)
      jdbc.update("insert into student_profiles (user_id, license_category) values (?, 'B')", id);
    users.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    admin = user(UserRole.ADMIN, "Amine", "Admin");
    secretary = user(UserRole.SECRETARY, "Sofia", "Secret");
    instructor = user(UserRole.INSTRUCTOR, "Karim", "Moniteur");
    student = user(UserRole.STUDENT, "Salma", "Benali");
    jdbc.update("update student_profiles set referent_instructor_id = ? where user_id = ?", instructor, student);
    offer = UUID.randomUUID();
    jdbc.update("insert into package_offers (id, name, license_category, driving_minutes, validity_days)"
        + " values (?, 'Pack effacement', 'B', 600, 180)", offer);
  }

  @AfterEach
  void clean() throws Exception {
    BLOCKED.clear();
    FAILING.clear();
    ERASED.clear();
    for (UUID u : users) {
      for (String key : jdbc.queryForList("select storage_key from student_documents where student_id = ? union all"
          + " select photo_key from users where id = ? and photo_key is not null", String.class, u, u))
        Files.deleteIfExists(file(key));
      jdbc.update("delete from student_documents where student_id = ?", u);
      jdbc.update("delete from package_ledger_entries where student_package_id in (select id from student_packages where student_id = ?)", u);
      jdbc.update("delete from student_packages where student_id = ?", u);
      jdbc.update("delete from erasure_requests where user_id = ?", u);
    }
    jdbc.update("delete from package_offers where id = ?", offer);
    for (UUID u : users) {
      jdbc.update("delete from audit_logs where actor_id = ? or entity_id = ? or new_values->>'userId' = ?", u, u.toString(), u.toString());
      jdbc.update("delete from refresh_tokens where user_id = ?", u);
      jdbc.update("delete from student_profiles where user_id = ?", u);
    }
    for (UUID u : users) jdbc.update("delete from users where id = ?", u);
  }

  private Path file(String key) {
    return storageRoot.resolve(key.substring(0, 2)).resolve(key);
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role = UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder b, Object body) throws Exception {
    return b.contentType("application/json").content(json.writeValueAsString(body));
  }

  private JsonNode body(ResultActions r) throws Exception {
    return json.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private UUID requestErasure() throws Exception {
    return UUID.fromString(body(as(student, withJson(post("/api/v1/me/erasure-request"), Map.of("reason", "Je déménage")))
        .andExpect(status().isCreated())).get("id").asText());
  }

  private ResultActions approve(UUID actor, UUID request) throws Exception {
    long version = jdbc.queryForObject("select version from erasure_requests where id = ?", Long.class, request);
    return as(actor, withJson(post("/api/v1/admin/erasure-requests/" + request + "/approve"), Map.of("expectedVersion", version)));
  }

  private UUID packageWithLedger(int heldMinutes) {
    UUID pkg = UUID.randomUUID();
    jdbc.update("insert into student_packages (id, student_id, offer_id, starts_on, expires_on, total_minutes, held_minutes)"
        + " values (?, ?, ?, current_date, current_date + 180, 600, ?)", pkg, student, offer, heldMinutes);
    jdbc.update("insert into package_ledger_entries (id, student_package_id, entry_type, minutes_delta, reason)"
        + " values (?, ?, 'CREDIT', 600, 'Achat')", UUID.randomUUID(), pkg);
    return pkg;
  }

  private List<String> actions(UUID entity) {
    return jdbc.queryForList("select action from audit_logs where entity_id = ? order by occurred_at, seq", String.class, entity.toString());
  }

  @Test
  void approvedRequestAnonymisesEverythingButKeepsLedgerAndJournal() throws Exception {
    packageWithLedger(0);
    as(student, multipart("/api/v1/me/documents").file(new MockMultipartFile("file", "cin-salma-benali.pdf", "application/pdf", PDF))
        .param("type", "NATIONAL_ID")).andExpect(status().isCreated());
    as(student, multipart(HttpMethod.PUT, "/api/v1/me/photo").file(new MockMultipartFile("file", "moi.png", "image/png", PNG)))
        .andExpect(status().isOk());
    // Trace contenant des données personnelles : changement d'email par la secrétaire.
    jdbc.update("insert into audit_logs (id, actor_id, actor_ip, module, action, entity_type, entity_id, old_values, new_values)"
        + " values (?, ?, '10.0.0.7', 'USERS', 'STUDENT_UPDATED', 'USER', ?, cast(? as jsonb), cast(? as jsonb))",
        UUID.randomUUID(), secretary, student.toString(),
        "{\"email\":\"salma@old.test\",\"firstName\":\"Salma\",\"licenseCategory\":\"A\"}",
        "{\"email\":\"salma@new.test\",\"licenseCategory\":\"B\"}");
    String docKey = jdbc.queryForObject("select storage_key from student_documents where student_id = ?", String.class, student);
    String photoKey = jdbc.queryForObject("select photo_key from users where id = ?", String.class, student);
    jdbc.update("insert into refresh_tokens (id, user_id, token_hash, expires_at) values (?, ?, ?, now() + interval '1 day')",
        UUID.randomUUID(), student, "h-" + student);

    UUID request = requestErasure();
    var review = body(as(admin, get("/api/v1/admin/erasure-requests/" + request)).andExpect(status().isOk()));
    assertThat(review.at("/item/firstName").asText()).isEqualTo("Salma");
    assertThat(review.get("blockers").size()).isZero();

    var done = body(approve(admin, request).andExpect(status().isOk()));
    assertThat(done.get("status").asText()).isEqualTo("COMPLETED");
    assertThat(done.get("reason").isNull()).isTrue(); // le commentaire de l'élève est effacé

    var account = jdbc.queryForMap("select email, phone, first_name, last_name, status, photo_key, password_hash from users where id = ?", student);
    assertThat(account.get("email")).isEqualTo("anonyme-" + student + "@invalid");
    assertThat(account.get("phone")).isNull();
    assertThat(account.get("first_name") + " " + account.get("last_name")).isEqualTo("Élève anonymisé");
    assertThat(account.get("status")).isEqualTo("DISABLED");
    assertThat(account.get("photo_key")).isNull();
    assertThat(account.get("password_hash")).isEqualTo("!");
    assertThat(jdbc.queryForMap("select status, referent_instructor_id from student_profiles where user_id = ?", student))
        .containsEntry("status", "ARCHIVED").containsEntry("referent_instructor_id", null);
    assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where user_id = ?", Integer.class, student)).isZero();

    // Pièces et photo : lignes et fichiers supprimés (après le commit).
    assertThat(jdbc.queryForObject("select count(*) from student_documents where student_id = ?", Integer.class, student)).isZero();
    assertThat(Files.exists(file(docKey))).isFalse();
    assertThat(Files.exists(file(photoKey))).isFalse();

    // Registre des heures conservé tel quel.
    assertThat(jdbc.queryForObject("select count(*) from package_ledger_entries e join student_packages p on p.id = e.student_package_id"
        + " where p.student_id = ?", Integer.class, student)).isEqualTo(1);

    // Journal conservé : valeurs personnelles effacées, action, auteur et IP gardés.
    var trace = jdbc.queryForMap("select actor_id, actor_ip, old_values::text as o, new_values::text as n from audit_logs"
        + " where action = 'STUDENT_UPDATED' and entity_id = ?", student.toString());
    assertThat(trace.get("actor_id")).isEqualTo(secretary);
    assertThat(trace.get("actor_ip")).isEqualTo("10.0.0.7");
    assertThat(trace.get("o") + " " + trace.get("n")).doesNotContain("salma@", "Salma").contains("[effacé]", "licenseCategory");
    String uploads = jdbc.queryForObject("select new_values::text from audit_logs where action = 'DOCUMENT_UPLOADED' and actor_id = ?",
        String.class, student);
    var upload = json.readTree(uploads);
    assertThat(upload.get("type").asText()).isEqualTo("NATIONAL_ID");
    assertThat(upload.get("sha256").asText()).isEqualTo("[effacé]");

    // Domaine d'un autre membre appelé dans la même opération.
    assertThat(ERASED).containsEntry(student, request);
    assertThat(actions(request)).containsExactly("ERASURE_APPROVED", "AUDIT_VALUES_ERASED", "ERASURE_COMPLETED");
    assertThat(actions(student)).contains("ERASURE_REQUESTED");

    // Plus de connexion possible.
    mvc.perform(withJson(post("/api/v1/auth/login"), Map.of("identifier", student + "@effacement.test", "password", "x")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void blockersPreventApprovalAndAreShownToTheAdmin() throws Exception {
    packageWithLedger(60);
    BLOCKED.put(student, "Leçon prévue le 12/01");
    UUID request = requestErasure();
    var review = body(as(admin, get("/api/v1/admin/erasure-requests/" + request)).andExpect(status().isOk()));
    assertThat(review.at("/blockers/PACKAGES/0").asText()).contains("60 min retenues");
    assertThat(review.at("/blockers/TEST_LESSONS/0").asText()).isEqualTo("Leçon prévue le 12/01");

    approve(admin, request).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ERASURE_BLOCKED"));
    assertThat(jdbc.queryForObject("select first_name from users where id = ?", String.class, student)).isEqualTo("Salma");
    assertThat(ERASED).isEmpty();
  }

  @Test
  void aFailingDomainCancelsTheWholeErasure() throws Exception {
    as(student, multipart("/api/v1/me/documents").file(new MockMultipartFile("file", "cin.pdf", "application/pdf", PDF))
        .param("type", "NATIONAL_ID")).andExpect(status().isCreated());
    String docKey = jdbc.queryForObject("select storage_key from student_documents where student_id = ?", String.class, student);
    FAILING.add(student);
    UUID request = requestErasure();
    approve(admin, request).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("ERASURE_FAILED"));

    // Tout ou rien : compte, pièce, fichier et demande inchangés.
    assertThat(jdbc.queryForObject("select email from users where id = ?", String.class, student)).isEqualTo(student + "@effacement.test");
    assertThat(jdbc.queryForObject("select count(*) from student_documents where student_id = ?", Integer.class, student)).isOne();
    assertThat(Files.exists(file(docKey))).isTrue();
    assertThat(jdbc.queryForObject("select status from erasure_requests where id = ?", String.class, request)).isEqualTo("REQUESTED");
  }

  @Test
  void onlyStudentsRequestAndOnlyTheAdminDecides() throws Exception {
    as(secretary, withJson(post("/api/v1/me/erasure-request"), Map.of())).andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ERASURE_STUDENTS_ONLY"));
    UUID request = requestErasure();
    as(student, withJson(post("/api/v1/me/erasure-request"), Map.of())).andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ERASURE_ALREADY_REQUESTED"));

    as(secretary, get("/api/v1/admin/erasure-requests")).andExpect(status().isForbidden());
    approve(secretary, request).andExpect(status().isForbidden());
    approve(student, request).andExpect(status().isForbidden());

    var list = body(as(admin, get("/api/v1/admin/erasure-requests")).andExpect(status().isOk()));
    assertThat(list.get("items").findValuesAsText("contact")).contains(student + "@effacement.test");
  }

  @Test
  void studentCanCancelAndAdminCanRejectWithAReason() throws Exception {
    UUID first = requestErasure();
    as(student, delete("/api/v1/me/erasure-request")).andExpect(status().isNoContent());
    as(student, get("/api/v1/me/erasure-request")).andExpect(jsonPath("$.status").value("CANCELLED"));
    approve(admin, first).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ERASURE_ALREADY_DECIDED"));

    UUID second = requestErasure();
    long version = jdbc.queryForObject("select version from erasure_requests where id = ?", Long.class, second);
    as(admin, withJson(post("/api/v1/admin/erasure-requests/" + second + "/reject"), Map.of("expectedVersion", version)))
        .andExpect(status().isBadRequest());
    as(admin, withJson(post("/api/v1/admin/erasure-requests/" + second + "/reject"),
            Map.of("expectedVersion", version + 1, "reason", "Dossier d'examen en cours")))
        .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("STALE_VERSION"));
    as(admin, withJson(post("/api/v1/admin/erasure-requests/" + second + "/reject"),
            Map.of("expectedVersion", version, "reason", "Dossier d'examen en cours")))
        .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
    as(student, get("/api/v1/me/erasure-request")).andExpect(jsonPath("$.decisionReason").value("Dossier d'examen en cours"));
    assertThat(actions(student)).containsSubsequence("ERASURE_REQUESTED", "ERASURE_CANCELLED", "ERASURE_REQUESTED");
    assertThat(actions(second)).containsExactly("ERASURE_REJECTED");
  }
}
