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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
      "edudrive.storage.local.root=${java.io.tmpdir}/edudrive-test-uploads"
    })
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class DossierHttpTests extends PostgresTestSupport {
  static final byte[] PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes();
  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
  static final LocalDate TODAY = LocalDate.now(ZoneId.of("Africa/Casablanca"));

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired ObjectMapper json;

  @Value("${java.io.tmpdir}/edudrive-test-uploads")
  Path storageRoot;

  private final List<UUID> users = new ArrayList<>();
  private UUID admin, secretary, student, other, instructor;

  private UUID user(UserRole role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Dossier', ?, 'ACTIVE')",
        id, id + "@dossier.test", role.name());
    if (role == UserRole.STUDENT)
      jdbc.update("insert into student_profiles (user_id, license_category) values (?, 'B')", id);
    users.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    admin = user(UserRole.ADMIN);
    secretary = user(UserRole.SECRETARY);
    student = user(UserRole.STUDENT);
    other = user(UserRole.STUDENT);
    instructor = user(UserRole.INSTRUCTOR);
  }

  @AfterEach
  void clean() throws Exception {
    for (UUID u : users) {
      for (String key : jdbc.queryForList("select storage_key from student_documents where student_id = ?", String.class, u))
        Files.deleteIfExists(fileOf(key));
      jdbc.update("delete from student_documents where student_id = ?", u);
    }
    for (UUID u : users) {
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from student_profiles where user_id = ?", u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private Path fileOf(String key) {
    return storageRoot.resolve(key.substring(0, 2)).resolve(key);
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role = UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private static MockMultipartHttpServletRequestBuilder upload(String path, String type, String name, byte[] content) {
    var request = multipart(path).file(new MockMultipartFile("file", name, "application/pdf", content));
    request.param("type", type);
    return request;
  }

  private JsonNode body(ResultActions r) throws Exception {
    return json.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private UUID ownUpload(String type, byte[] content) throws Exception {
    return UUID.fromString(body(as(student, upload("/api/v1/me/documents", type, "piece.pdf", content))
        .andExpect(status().isCreated())).get("id").asText());
  }

  private String adminDocs() {
    return "/api/v1/admin/students/" + student + "/documents";
  }

  private ResultActions review(UUID doc, String decision, String reason, String expiresOn) throws Exception {
    long version = jdbc.queryForObject("select version from student_documents where id = ?", Long.class, doc);
    var input = new HashMap<String, Object>();
    input.put("decision", decision);
    input.put("reason", reason);
    input.put("expiresOn", expiresOn);
    input.put("expectedVersion", version);
    return as(secretary, put(adminDocs() + "/" + doc + "/review")
        .contentType("application/json").content(json.writeValueAsString(input)));
  }

  private List<String> actions(UUID actor) {
    return jdbc.queryForList("select action from audit_logs where actor_id = ? order by occurred_at, seq", String.class, actor);
  }

  // --- Envoi ---

  @Test
  void studentUploadsAPieceStoredPrivately() throws Exception {
    var doc = body(as(student, upload("/api/v1/me/documents", "NATIONAL_ID", "cin recto.pdf", PDF))
        .andExpect(status().isCreated()));
    assertThat(doc.get("status").asText()).isEqualTo("PENDING");
    assertThat(doc.get("fileName").asText()).isEqualTo("cin recto.pdf");
    assertThat(doc.get("contentType").asText()).isEqualTo("application/pdf");
    assertThat(doc.get("sha256").asText()).hasSize(64);
    assertThat(doc.get("downloadPath").asText()).isEqualTo("/api/v1/me/documents/" + doc.get("id").asText() + "/content");
    assertThat(doc.has("storageKey")).isFalse();

    String key = jdbc.queryForObject("select storage_key from student_documents where id = ?::uuid", String.class, doc.get("id").asText());
    assertThat(Files.readAllBytes(fileOf(key))).isEqualTo(PDF);
    assertThat(actions(student)).containsExactly("DOCUMENT_UPLOADED");
  }

  @Test
  void wrongTypesAndSizesAreRefusedWithoutStoringAnything() throws Exception {
    byte[] exe = {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0};
    as(student, upload("/api/v1/me/documents", "NATIONAL_ID", "cin.pdf", exe))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("FILE_TYPE_NOT_ALLOWED"));
    as(student, upload("/api/v1/me/documents", "ID_PHOTO", "photo.pdf", PDF))
        .andExpect(jsonPath("$.code").value("FILE_TYPE_NOT_ALLOWED"));
    as(student, upload("/api/v1/me/documents", "NATIONAL_ID", "gros.pdf", Arrays.copyOf(PDF, 5 * 1024 * 1024 + 1)))
        .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));
    as(student, upload("/api/v1/me/documents", "PASSPORT", "p.pdf", PDF)).andExpect(status().isBadRequest());
    as(student, multipart("/api/v1/me/documents").param("type", "NATIONAL_ID")).andExpect(status().isBadRequest());
    as(student, upload("/api/v1/me/documents", "NATIONAL_ID", "cin.pdf", PDF).param("expiresOn", TODAY.plusYears(1).toString()))
        .andExpect(jsonPath("$.code").value("EXPIRY_NOT_ALLOWED"));
    for (var date : List.of(TODAY.minusDays(1), TODAY))
      as(student, upload("/api/v1/me/documents", "MEDICAL_CERTIFICATE", "cm.pdf", PDF).param("expiresOn", date.toString()))
          .andExpect(jsonPath("$.code").value("DOCUMENT_EXPIRED"));
    as(student, upload("/api/v1/me/documents", "MEDICAL_CERTIFICATE", "cm.pdf", PDF).param("expiresOn", TODAY.plusYears(11).toString()))
        .andExpect(jsonPath("$.code").value("INVALID_EXPIRY"));
    assertThat(jdbc.queryForObject("select count(*) from student_documents where student_id = ?", Long.class, student)).isZero();
    assertThat(actions(student)).isEmpty();
  }

  // --- Droits ---

  @Test
  void onlyTheStudentAndTheOfficeSeeThePieces() throws Exception {
    UUID doc = ownUpload("NATIONAL_ID", PDF);
    // Un autre élève ne voit pas la pièce par son propre espace, ni par l'espace du personnel.
    as(other, get("/api/v1/me/documents/" + doc + "/content")).andExpect(status().isNotFound());
    as(other, get(adminDocs() + "/" + doc + "/content")).andExpect(status().isForbidden());
    // Le moniteur n'a aucun accès aux pièces (il ne verra que la photo, sous-étape 11d).
    as(instructor, get(adminDocs() + "/" + doc + "/content")).andExpect(status().isForbidden());
    as(instructor, get("/api/v1/admin/students/" + student + "/dossier")).andExpect(status().isForbidden());
    as(instructor, get("/api/v1/me/documents")).andExpect(status().isForbidden());
    mvc.perform(get(adminDocs() + "/" + doc + "/content")).andExpect(status().isUnauthorized());
    // Identifiant de pièce d'un autre élève dans l'adresse du personnel : introuvable.
    as(secretary, get("/api/v1/admin/students/" + other + "/documents/" + doc + "/content"))
        .andExpect(status().isNotFound());
    assertThat(actions(secretary)).isEmpty();
  }

  // --- Traces des accès sensibles (§4) ---

  @Test
  void dossierConsultationAndEveryDownloadAreTraced() throws Exception {
    UUID doc = ownUpload("NATIONAL_ID", PDF);

    as(secretary, get("/api/v1/admin/students/" + student + "/dossier"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.complete").value(false))
        .andExpect(jsonPath("$.checklist[?(@.type == 'NATIONAL_ID')].status").value("PENDING"))
        .andExpect(jsonPath("$.checklist[?(@.type == 'ID_PHOTO')].status").value("MISSING"))
        .andExpect(jsonPath("$.checklist[?(@.required == true)].type").value(
            org.hamcrest.Matchers.containsInAnyOrder("NATIONAL_ID", "ID_PHOTO", "MEDICAL_CERTIFICATE", "PROOF_OF_ADDRESS")));

    var download = as(secretary, get(adminDocs() + "/" + doc + "/content"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Cache-Control", "no-store"))
        .andReturn().getResponse();
    assertThat(download.getContentAsByteArray()).isEqualTo(PDF);

    as(student, get("/api/v1/me/documents/" + doc + "/content")).andExpect(status().isOk());
    as(student, get("/api/v1/me/documents")).andExpect(status().isOk()); // ses propres données : non tracé

    assertThat(actions(secretary)).containsExactly("STUDENT_FILE_VIEWED", "DOCUMENT_DOWNLOADED");
    assertThat(actions(student)).containsExactly("DOCUMENT_UPLOADED", "DOCUMENT_DOWNLOADED");
    var viewed = jdbc.queryForMap(
        "select entity_type, entity_id from audit_logs where actor_id = ? and action = 'STUDENT_FILE_VIEWED'", secretary);
    assertThat(viewed).containsEntry("entity_type", "STUDENT").containsEntry("entity_id", student.toString());
    var downloaded = jdbc.queryForObject(
        "select new_values::text from audit_logs where actor_id = ? and action = 'DOCUMENT_DOWNLOADED'", String.class, secretary);
    assertThat(downloaded).contains("NATIONAL_ID", student.toString());
  }

  // --- Relecture et dossier complet ---

  @Test
  void reviewIsMotivatedVersionedAndCompletesTheDossier() throws Exception {
    UUID cin = ownUpload("NATIONAL_ID", PDF);
    UUID photo = ownUpload("ID_PHOTO", PNG);
    UUID medical = UUID.fromString(body(as(student,
            upload("/api/v1/me/documents", "MEDICAL_CERTIFICATE", "cm.pdf", PDF).param("expiresOn", TODAY.plusMonths(6).toString())))
        .get("id").asText());
    UUID address = ownUpload("PROOF_OF_ADDRESS", PDF);

    review(cin, "REJECTED", null, null).andExpect(jsonPath("$.code").value("REASON_REQUIRED"));
    review(cin, "REJECTED", "Copie illisible", null)
        .andExpect(jsonPath("$.status").value("REJECTED"))
        .andExpect(jsonPath("$.rejectionReason").value("Copie illisible"));
    review(cin, "VALIDATED", null, null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DOCUMENT_ALREADY_REVIEWED"));

    UUID cin2 = ownUpload("NATIONAL_ID", PDF);
    for (UUID d : List.of(cin2, photo, address)) review(d, "VALIDATED", null, null).andExpect(status().isOk());
    review(medical, "VALIDATED", null, null)
        .andExpect(jsonPath("$.expiresOn").value(TODAY.plusMonths(6).toString())); // date de l'élève gardée

    as(student, get("/api/v1/me/documents"))
        .andExpect(jsonPath("$.complete").value(true))
        .andExpect(jsonPath("$.checklist[?(@.type == 'NATIONAL_ID')].documentId").value(cin2.toString()));
    assertThat(actions(secretary)).containsExactly(
        "DOCUMENT_REJECTED", "DOCUMENT_VALIDATED", "DOCUMENT_VALIDATED", "DOCUMENT_VALIDATED", "DOCUMENT_VALIDATED");

    // Version périmée : refus.
    UUID extra = ownUpload("OTHER", PDF);
    as(secretary, put(adminDocs() + "/" + extra + "/review").contentType("application/json")
            .content("{\"decision\":\"VALIDATED\",\"expectedVersion\":99}"))
        .andExpect(jsonPath("$.code").value("STALE_VERSION"));
  }

  @Test
  void anExpiredMedicalCertificateMakesTheDossierIncomplete() throws Exception {
    UUID medical = UUID.fromString(body(as(student,
            upload("/api/v1/me/documents", "MEDICAL_CERTIFICATE", "cm.pdf", PDF))).get("id").asText());
    review(medical, "VALIDATED", null, TODAY.plusDays(10).toString())
        .andExpect(jsonPath("$.status").value("VALIDATED"));

    jdbc.update("update student_documents set expires_on = ? where id = ?", TODAY.minusDays(1), medical);
    as(student, get("/api/v1/me/documents"))
        .andExpect(jsonPath("$.documents[0].status").value("EXPIRED"))
        .andExpect(jsonPath("$.checklist[?(@.type == 'MEDICAL_CERTIFICATE')].status").value("EXPIRED"))
        .andExpect(jsonPath("$.complete").value(false));
    // En base, le statut reste VALIDATED : EXPIRED est calculé à la lecture.
    assertThat(jdbc.queryForObject("select status from student_documents where id = ?", String.class, medical))
        .isEqualTo("VALIDATED");
  }

  @Test
  void theSameFileIsNotAddedTwiceUnlessItWasRejected() throws Exception {
    UUID first = ownUpload("NATIONAL_ID", PDF);
    as(student, upload("/api/v1/me/documents", "NATIONAL_ID", "copie.pdf", PDF))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DUPLICATE_DOCUMENT"));
    ownUpload("PROOF_OF_ADDRESS", PDF); // même fichier, autre pièce
    review(first, "REJECTED", "Copie illisible", null).andExpect(status().isOk());
    ownUpload("NATIONAL_ID", PDF);
  }

  // --- Guichet et suppression ---

  @Test
  void theOfficeCanUploadAtTheDesk() throws Exception {
    as(secretary, upload(adminDocs(), "PROOF_OF_ADDRESS", "facture.pdf", PDF))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.uploadedBy").value(secretary.toString()))
        .andExpect(jsonPath("$.downloadPath").value(org.hamcrest.Matchers.startsWith(adminDocs())));
    as(secretary, upload("/api/v1/admin/students/" + instructor + "/documents", "NATIONAL_ID", "x.pdf", PDF))
        .andExpect(status().isNotFound());
  }

  @Test
  void aPendingPieceCanBeWithdrawnAndItsFileIsRemoved() throws Exception {
    UUID doc = ownUpload("OTHER", PDF);
    String key = jdbc.queryForObject("select storage_key from student_documents where id = ?", String.class, doc);
    as(other, delete("/api/v1/me/documents/" + doc)).andExpect(status().isNotFound());
    as(student, delete("/api/v1/me/documents/" + doc)).andExpect(status().isNoContent());
    assertThat(Files.exists(fileOf(key))).isFalse();
    assertThat(actions(student)).containsExactly("DOCUMENT_UPLOADED", "DOCUMENT_DELETED");

    UUID reviewed = ownUpload("OTHER", PDF);
    review(reviewed, "VALIDATED", null, null);
    as(student, delete("/api/v1/me/documents/" + reviewed))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DOCUMENT_ALREADY_REVIEWED"));
  }
}
