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
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipInputStream;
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

/** Export RGPD de bout en bout : sections M1, fichiers, domaine d'un autre membre, fréquence. */
@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
      "edudrive.storage.local.root=${java.io.tmpdir}/edudrive-test-uploads"
    })
@AutoConfigureMockMvc
@Import({TestDatabaseGuard.class, PersonalDataHttpTests.OtherDomain.class})
class PersonalDataHttpTests extends PostgresTestSupport {
  static final byte[] PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes();
  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

  /** Les élèves pour lesquels le faux domaine d'un autre membre tombe en panne. */
  static final Set<UUID> FAILING = Collections.synchronizedSet(new HashSet<>());

  /** Simule la contribution d'un autre membre (par exemple M2), déclarée par un simple bean. */
  @TestConfiguration
  static class OtherDomain {
    @Bean
    PersonalDataContributor bookingLikeContributor() {
      return new PersonalDataContributor() {
        public String domain() {
          return "TEST_BOOKING";
        }

        public Map<String, Object> export(UUID userId) {
          if (FAILING.contains(userId)) throw new IllegalStateException("panne simulée");
          return Map.of("lessons", List.of(Map.of("startsAt", "2030-01-01T09:00:00Z")));
        }

        public void erase(UUID userId, UUID requestId) {}
      };
    }
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired ObjectMapper json;

  @Value("${java.io.tmpdir}/edudrive-test-uploads")
  Path storageRoot;

  private UUID student;
  private UUID offer;

  @BeforeEach
  void prepare() {
    student = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, phone, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, '+212600000099', 'secret-hash-ne-doit-pas-sortir', 'Nadia', 'Export', 'STUDENT', 'ACTIVE')",
        student, student + "@rgpd.test");
    jdbc.update("insert into student_profiles (user_id, license_category) values (?, 'B')", student);
    offer = UUID.randomUUID();
    jdbc.update(
        "insert into package_offers (id, name, license_category, driving_minutes, validity_days)"
            + " values (?, 'Pack RGPD', 'B', 600, 180)", offer);
    UUID pkg = UUID.randomUUID();
    jdbc.update(
        "insert into student_packages (id, student_id, offer_id, starts_on, expires_on, total_minutes)"
            + " values (?, ?, ?, current_date, current_date + 180, 600)", pkg, student, offer);
    jdbc.update(
        "insert into package_ledger_entries (id, student_package_id, entry_type, minutes_delta, reason)"
            + " values (?, ?, 'CREDIT', 600, 'Achat')", UUID.randomUUID(), pkg);
  }

  @AfterEach
  void clean() throws Exception {
    FAILING.clear();
    for (String key : jdbc.queryForList(
        "select storage_key from student_documents where student_id = ? union all"
            + " select photo_key from users where id = ? and photo_key is not null", String.class, student, student))
      Files.deleteIfExists(storageRoot.resolve(key.substring(0, 2)).resolve(key));
    jdbc.update("delete from student_documents where student_id = ?", student);
    jdbc.update("delete from package_ledger_entries where student_package_id in (select id from student_packages where student_id = ?)", student);
    jdbc.update("delete from student_packages where student_id = ?", student);
    jdbc.update("delete from package_offers where id = ?", offer);
    jdbc.update("delete from audit_logs where actor_id = ? or entity_id = ?", student, student.toString());
    jdbc.update("delete from student_profiles where user_id = ?", student);
    jdbc.update("delete from users where id = ?", student);
  }

  private ResultActions as(MockHttpServletRequestBuilder request) throws Exception {
    return mvc.perform(request.header("Authorization",
        "Bearer " + jwt.createAccessToken(new AuthenticatedUser(student, UserRole.STUDENT))));
  }

  /** Télécharge l'archive (réponse en flux : second passage par MockMvc). */
  private Map<String, byte[]> export() throws Exception {
    var started = as(get("/api/v1/me/personal-data")).andExpect(request().asyncStarted()).andReturn();
    var response = mvc.perform(asyncDispatch(started))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/zip"))
        .andExpect(header().string("Cache-Control", "no-store"))
        .andReturn().getResponse();
    var entries = new LinkedHashMap<String, byte[]>();
    try (var zip = new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
      for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) entries.put(e.getName(), zip.readAllBytes());
    }
    return entries;
  }

  private void uploadEverything() throws Exception {
    as(multipart("/api/v1/me/documents").file(new MockMultipartFile("file", "cin.pdf", "application/pdf", PDF))
        .param("type", "NATIONAL_ID")).andExpect(status().isCreated());
    as(multipart(HttpMethod.PUT, "/api/v1/me/photo").file(new MockMultipartFile("file", "moi.png", "image/png", PNG)))
        .andExpect(status().isOk());
  }

  @Test
  void archiveHoldsEveryDomainAndTheFilesButNoSecret() throws Exception {
    uploadEverything();
    var zip = export();
    String text = new String(zip.get("donnees.json"));
    JsonNode doc = json.readTree(text);

    assertThat(doc.get("format").asText()).isEqualTo("edudrive-personal-data/1");
    JsonNode domains = doc.get("domains");
    assertThat(domains.fieldNames()).toIterable()
        .containsExactly("ACCOUNT", "ACTIVITY", "DOSSIER", "PACKAGES", "TEST_BOOKING");
    assertThat(domains.at("/ACCOUNT/account/email").asText()).isEqualTo(student + "@rgpd.test");
    assertThat(domains.at("/ACCOUNT/account/hasPhoto").asBoolean()).isTrue();
    assertThat(domains.at("/ACCOUNT/studentProfile/licenseCategory").asText()).isEqualTo("B");
    assertThat(domains.at("/PACKAGES/packages/0/offerName").asText()).isEqualTo("Pack RGPD");
    assertThat(domains.at("/PACKAGES/ledger/0/minutesDelta").asInt()).isEqualTo(600);
    assertThat(domains.at("/DOSSIER/documents/0/documentType").asText()).isEqualTo("NATIONAL_ID");
    assertThat(domains.at("/TEST_BOOKING/lessons")).hasSize(1);
    assertThat(text).contains("DOCUMENT_UPLOADED", "PHOTO_UPDATED");
    // Jamais de secret ni de clé de stockage interne.
    assertThat(text).doesNotContain("secret-hash-ne-doit-pas-sortir", "passwordHash", "totpSecret", "storageKey");

    var pdf = zip.keySet().stream().filter(n -> n.startsWith("fichiers/DOSSIER/1-NATIONAL_ID-")).findFirst();
    assertThat(pdf).isPresent();
    assertThat(zip.get(pdf.get())).isEqualTo(PDF);
    assertThat(zip.get("fichiers/ACCOUNT/1-photo-profil.png")).isEqualTo(PNG);
    assertThat(doc.has("missingFiles")).isFalse();

    assertThat(jdbc.queryForObject(
            "select count(*) from audit_logs where action = 'PERSONAL_DATA_EXPORTED' and actor_id = ?", Integer.class, student))
        .isEqualTo(1);
  }

  @Test
  void oneExportEveryFewMinutes() throws Exception {
    export();
    as(get("/api/v1/me/personal-data")).andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("EXPORT_TOO_FREQUENT"));
    // Le délai passé, l'export est de nouveau possible.
    jdbc.update("update audit_logs set occurred_at = occurred_at - interval '6 minutes'"
        + " where action = 'PERSONAL_DATA_EXPORTED' and entity_id = ?", student.toString());
    export();
  }

  @Test
  void aFailingDomainFailsTheWholeExportWithoutUsingTheQuota() throws Exception {
    FAILING.add(student);
    as(get("/api/v1/me/personal-data")).andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("EXPORT_UNAVAILABLE"));
    assertThat(jdbc.queryForObject(
            "select count(*) from audit_logs where action = 'PERSONAL_DATA_EXPORTED' and entity_id = ?",
            Integer.class, student.toString())).isZero();
    FAILING.clear();
    export(); // pas bloqué par la limite : l'essai raté ne compte pas
  }

  @Test
  void aFileMissingFromStorageIsListedInsteadOfBreakingTheArchive() throws Exception {
    uploadEverything();
    String key = jdbc.queryForObject("select storage_key from student_documents where student_id = ?", String.class, student);
    Files.delete(storageRoot.resolve(key.substring(0, 2)).resolve(key));
    var zip = export();
    JsonNode doc = json.readTree(zip.get("donnees.json"));
    assertThat(doc.get("missingFiles")).hasSize(1);
    assertThat(zip.get("fichiers/ACCOUNT/1-photo-profil.png")).isEqualTo(PNG);
  }

  @Test
  void anonymousCallersAreRefused() throws Exception {
    mvc.perform(get("/api/v1/me/personal-data")).andExpect(status().isUnauthorized());
  }
}
