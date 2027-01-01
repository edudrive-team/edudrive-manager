package com.edudrive.users.web;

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
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** GET /api/v1/instructors : élèves en formation et personnel, sans coordonnées. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class InstructorDirectoryHttpTests extends PostgresTestSupport {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;

  private final List<UUID> created = new ArrayList<>();
  private String tag;
  private UUID secretary, instructorB, instructorBC, instructorC, disabledB;

  private UUID insert(UserRole role, String status, String firstName, String... categories) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, phone, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, 'x', ?, ?, ?, ?)",
        id,
        id + "@moniteurs.test",
        "+2126" + String.format("%08d", Math.floorMod(id.getLeastSignificantBits(), 100_000_000L)),
        firstName,
        tag,
        role.name(),
        status);
    for (String c : categories)
      jdbc.update(
          "insert into instructor_categories (instructor_id, license_category) values (?, ?)",
          id,
          c);
    created.add(id);
    return id;
  }

  private UUID student(String category, String studentStatus) {
    UUID id = insert(UserRole.STUDENT, "ACTIVE", "Eleve");
    jdbc.update(
        "insert into student_profiles (user_id, license_category, status) values (?, ?, ?)",
        id,
        category,
        studentStatus);
    return id;
  }

  @BeforeEach
  void prepare() {
    // Lettres seulement : sert de nom de famille.
    tag =
        "T"
            + UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                .chars().mapToObj(c -> String.valueOf((char) ('a' + Character.digit(c, 16))))
                .collect(java.util.stream.Collectors.joining());
    secretary = insert(UserRole.SECRETARY, "ACTIVE", "Sara");
    instructorB = insert(UserRole.INSTRUCTOR, "ACTIVE", "Karim", "B");
    instructorBC = insert(UserRole.INSTRUCTOR, "ACTIVE", "Amal", "B", "C");
    instructorC = insert(UserRole.INSTRUCTOR, "ACTIVE", "Hamza", "C");
    disabledB = insert(UserRole.INSTRUCTOR, "DISABLED", "Nadia", "B");
  }

  @AfterEach
  void clean() {
    for (UUID id : created) jdbc.update("delete from student_profiles where user_id = ?", id);
    for (UUID id : created) jdbc.update("delete from users where id = ?", id);
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role =
        UserRole.valueOf(
            jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(
        request.header(
            "Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  /** Seulement les moniteurs de ce test : la base de test est partagée. */
  private List<JsonNode> mine(ResultActions result) throws Exception {
    JsonNode body = json.readTree(result.andReturn().getResponse().getContentAsString());
    Set<String> ids = new HashSet<>();
    created.forEach(id -> ids.add(id.toString()));
    return StreamSupport.stream(body.spliterator(), false)
        .filter(n -> ids.contains(n.get("id").asText()))
        .toList();
  }

  private static List<String> ids(List<JsonNode> nodes) {
    return nodes.stream().map(n -> n.get("id").asText()).toList();
  }

  @Test
  void studentSeesActiveInstructorsOfHisCategoryWithoutContactDetails() throws Exception {
    UUID student = student("B", "ACTIVE");

    var rows = mine(as(student, get("/api/v1/instructors")).andExpect(status().isOk()));

    assertThat(ids(rows))
        .containsExactlyInAnyOrder(instructorB.toString(), instructorBC.toString())
        .doesNotContain(instructorC.toString(), disabledB.toString(), secretary.toString());
    JsonNode amal = rows.stream().filter(n -> n.get("id").asText().equals(instructorBC.toString())).findFirst().orElseThrow();
    assertThat(amal.get("firstName").asText()).isEqualTo("Amal");
    assertThat(amal.get("lastName").asText()).isEqualTo(tag);
    assertThat(amal.get("categories").toString()).isEqualTo("[\"B\",\"C\"]");
    var fields = new ArrayList<String>();
    amal.fieldNames().forEachRemaining(fields::add);
    assertThat(fields).containsExactly("id", "firstName", "lastName", "categories");
  }

  @Test
  void studentCannotWidenTheListWithAnotherCategory() throws Exception {
    UUID student = student("B", "ACTIVE");

    var rows =
        mine(as(student, get("/api/v1/instructors").param("licenseCategory", "C")).andExpect(status().isOk()));

    assertThat(ids(rows)).containsExactlyInAnyOrder(instructorB.toString(), instructorBC.toString());
  }

  @Test
  void studentNotInTrainingIsRefused() throws Exception {
    UUID suspended = student("B", "SUSPENDED");

    as(suspended, get("/api/v1/instructors"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("STUDENT_NOT_ACTIVE"));
  }

  @Test
  void staffSeesAllActiveInstructorsAndCanFilter() throws Exception {
    var all = mine(as(secretary, get("/api/v1/instructors")).andExpect(status().isOk()));
    // Même nom de famille : tri par prénom (Amal, Hamza, Karim).
    assertThat(ids(all))
        .containsExactly(instructorBC.toString(), instructorC.toString(), instructorB.toString());

    var onlyC =
        mine(as(instructorB, get("/api/v1/instructors").param("licenseCategory", "C")).andExpect(status().isOk()));
    assertThat(ids(onlyC)).containsExactlyInAnyOrder(instructorBC.toString(), instructorC.toString());
  }

  @Test
  void anonymousIsRefused() throws Exception {
    mvc.perform(get("/api/v1/instructors"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
  }
}
