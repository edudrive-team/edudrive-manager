package com.edudrive.users.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
      "edudrive.storage.local.root=${java.io.tmpdir}/edudrive-test-photos"
    })
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class ProfilePhotoHttpTests extends PostgresTestSupport {
  static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
  static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;

  @Value("${java.io.tmpdir}/edudrive-test-photos")
  Path storageRoot;

  private final List<UUID> users = new ArrayList<>();
  private UUID student, secretary, referent, otherInstructor, otherStudent;

  private UUID user(UserRole role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Photo', ?, 'ACTIVE')",
        id, id + "@photo.test", role.name());
    users.add(id);
    return id;
  }

  @BeforeEach
  void prepare() {
    secretary = user(UserRole.SECRETARY);
    referent = user(UserRole.INSTRUCTOR);
    otherInstructor = user(UserRole.INSTRUCTOR);
    student = user(UserRole.STUDENT);
    otherStudent = user(UserRole.STUDENT);
    jdbc.update(
        "insert into student_profiles (user_id, license_category, referent_instructor_id) values (?, 'B', ?)",
        student, referent);
    jdbc.update("insert into student_profiles (user_id, license_category) values (?, 'B')", otherStudent);
  }

  @AfterEach
  void clean() throws Exception {
    for (UUID u : users) {
      String key = jdbc.queryForObject("select photo_key from users where id = ?", String.class, u);
      if (key != null) Files.deleteIfExists(fileOf(key));
      jdbc.update("delete from audit_logs where actor_id = ?", u);
      jdbc.update("delete from student_profiles where user_id = ?", u);
    }
    for (UUID u : users) jdbc.update("delete from users where id = ?", u);
  }

  private Path fileOf(String key) {
    return storageRoot.resolve(key.substring(0, 2)).resolve(key);
  }

  private String photoKey(UUID u) {
    return jdbc.queryForObject("select photo_key from users where id = ?", String.class, u);
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role = UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private ResultActions send(UUID actor, String name, byte[] content) throws Exception {
    return as(actor, multipart(HttpMethod.PUT, "/api/v1/me/photo")
        .file(new MockMultipartFile("file", name, "image/png", content)));
  }

  private String photoPath(UUID u) {
    return "/api/v1/users/" + u + "/photo";
  }

  @Test
  void userSetsTheirPhotoAndSeesItInTheirProfile() throws Exception {
    as(student, get("/api/v1/me")).andExpect(jsonPath("$.photoPath").doesNotExist());
    send(student, "moi.png", PNG)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.photoPath").value(photoPath(student)));
    as(student, get("/api/v1/me")).andExpect(jsonPath("$.photoPath").value(photoPath(student)));

    var response = as(student, get(photoPath(student)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "image/png"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Cache-Control", "no-store"))
        .andReturn().getResponse();
    assertThat(response.getContentAsByteArray()).isEqualTo(PNG);
    assertThat(jdbc.queryForList("select action from audit_logs where actor_id = ?", String.class, student))
        .containsExactly("PHOTO_UPDATED");
  }

  @Test
  void onlyImagesUpToTwoMegabytes() throws Exception {
    send(student, "photo.png", "%PDF-1.7 faux".getBytes())
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("FILE_TYPE_NOT_ALLOWED"));
    send(student, "grosse.jpg", Arrays.copyOf(JPEG, 2 * 1024 * 1024 + 1))
        .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));
    assertThat(photoKey(student)).isNull();
  }

  @Test
  void replacingDeletesTheOldFile() throws Exception {
    send(student, "a.png", PNG);
    String first = photoKey(student);
    send(student, "b.jpg", JPEG).andExpect(status().isOk());
    String second = photoKey(student);
    assertThat(second).isNotEqualTo(first);
    assertThat(Files.exists(fileOf(first))).isFalse();
    as(student, get(photoPath(student))).andExpect(header().string("Content-Type", "image/jpeg"));
  }

  @Test
  void whoCanSeeAStudentPhoto() throws Exception {
    send(student, "moi.png", PNG);
    as(secretary, get(photoPath(student))).andExpect(status().isOk());
    as(referent, get(photoPath(student))).andExpect(status().isOk());
    // Même réponse qu'une photo absente : aucun indice pour les autres.
    as(otherInstructor, get(photoPath(student))).andExpect(status().isNotFound());
    as(otherStudent, get(photoPath(student))).andExpect(status().isNotFound());
    mvc.perform(get(photoPath(student))).andExpect(status().isUnauthorized());
    // Le moniteur référent ne voit que la photo, pas le dossier.
    as(referent, get("/api/v1/admin/students/" + student + "/dossier")).andExpect(status().isForbidden());
  }

  @Test
  void removingThePhoto() throws Exception {
    send(student, "moi.png", PNG);
    String key = photoKey(student);
    as(student, delete("/api/v1/me/photo")).andExpect(status().isNoContent());
    assertThat(Files.exists(fileOf(key))).isFalse();
    as(student, get(photoPath(student))).andExpect(status().isNotFound());
    as(student, get("/api/v1/me")).andExpect(jsonPath("$.photoPath").doesNotExist());
    as(student, delete("/api/v1/me/photo")).andExpect(status().isNoContent()); // idempotent
    assertThat(jdbc.queryForList("select action from audit_logs where actor_id = ? order by occurred_at, seq", String.class, student))
        .containsExactly("PHOTO_UPDATED", "PHOTO_REMOVED");
  }
}
