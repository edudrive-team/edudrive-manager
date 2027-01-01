package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.model.OAuthIdentity;
import com.edudrive.auth.domain.model.OAuthProvider;
import com.edudrive.auth.support.FakeOAuthTokenVerifier;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.users.infrastructure.privacy.AccountDataContributor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Connexion avec Google (cahier §3.1.1), de bout en bout avec un faux vérificateur. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import({TestDatabaseGuard.class, FakeOAuthTokenVerifier.Config.class})
class OAuthHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";
  private static final String HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired FakeOAuthTokenVerifier google;
  @Autowired AccountDataContributor privacy;

  private String email;
  private String subject;

  @BeforeEach
  void identity() {
    subject = "g-" + UUID.randomUUID();
    email = subject + "@oauth.test";
    allow("jeton", subject, email, true, "Salma", "Berrada");
  }

  @AfterEach
  void clean() {
    google.tokens.clear();
    for (UUID id : jdbc.queryForList("select id from users where email like 'g-%@oauth.test'", UUID.class)) {
      jdbc.update("delete from audit_logs where entity_id = ? or actor_id = ?", id.toString(), id);
      jdbc.update("delete from users where id = ?", id);
    }
  }

  private void allow(String token, String sub, String mail, boolean verified, String first, String last) {
    google.tokens.put(token, new OAuthIdentity(OAuthProvider.GOOGLE, sub, mail, verified, first, last));
  }

  private UUID user(String role, String status) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, 'Sara', 'Test', ?, ?)",
        id, email, HASH, role, status);
    return id;
  }

  private ResultActions send(String path, Object body) throws Exception {
    return mvc.perform(
        post("/api/v1/auth/" + path).contentType("application/json").content(json.writeValueAsString(body)));
  }

  private ResultActions login(String token) throws Exception {
    return send("oauth/google", Map.of("idToken", token));
  }

  private JsonNode body(ResultActions r) throws Exception {
    return json.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private List<String> audit(UUID id) {
    // OFF_HOURS_ACCESS dépend de l'heure à laquelle les tests tournent.
    return jdbc.queryForList(
        "select action from audit_logs where entity_id = ? and action <> 'OFF_HOURS_ACCESS' order by occurred_at, seq", String.class, id.toString());
  }

  private int links(UUID id) {
    return jdbc.queryForObject("select count(*) from oauth_identities where user_id = ?", Integer.class, id);
  }

  @Test
  void activeAccountWithTheSameEmailIsLinkedAndSignedIn() throws Exception {
    UUID id = user("SECRETARY", "ACTIVE");
    JsonNode session =
        body(login("jeton").andExpect(status().isOk()).andExpect(jsonPath("$.accountCreated").value(false)));
    assertThat(session.at("/user/id").asText()).isEqualTo(id.toString());
    mvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + session.get("accessToken").asText()))
        .andExpect(status().isOk());
    send("refresh", Map.of("refreshToken", session.get("refreshToken").asText())).andExpect(status().isOk());
    assertThat(audit(id)).containsExactly("OAUTH_LINKED", "LOGIN_SUCCESS");
    assertThat(
            jdbc.queryForObject(
                "select new_values->>'provider' from audit_logs where entity_id = ? and action = 'LOGIN_SUCCESS'",
                String.class, id.toString()))
        .isEqualTo("GOOGLE");
    // Le mot de passe existant reste valable.
    send("login", Map.of("identifier", email, "password", PASSWORD)).andExpect(status().isOk());
  }

  @Test
  void linkedAccountIsFoundBySubjectEvenIfTheGoogleEmailChanges() throws Exception {
    UUID id = user("STUDENT", "ACTIVE");
    login("jeton").andExpect(status().isOk());
    allow("jeton", subject, "g-nouveau-" + subject + "@oauth.test", true, "Salma", "Berrada");
    login("jeton").andExpect(status().isOk()).andExpect(jsonPath("$.user.id").value(id.toString()));
    assertThat(links(id)).isEqualTo(1);
  }

  @Test
  void emailGivenToAnotherGoogleAccountDoesNotOpenTheLinkedOne() throws Exception {
    UUID id = user("STUDENT", "ACTIVE");
    login("jeton").andExpect(status().isOk());
    allow("autre", "g-autre-" + subject, email, true, "Autre", "Personne");
    login("autre").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("OAUTH_ACCOUNT_MISMATCH"));
    assertThat(links(id)).isEqualTo(1);
  }

  @Test
  void unknownEmailCreatesAnActiveStudentWhoChoosesTheCategoryLater() throws Exception {
    JsonNode session =
        body(login("jeton").andExpect(status().isOk()).andExpect(jsonPath("$.accountCreated").value(true)));
    UUID id = UUID.fromString(session.at("/user/id").asText());
    assertThat(session.at("/user/role").asText()).isEqualTo("STUDENT");
    assertThat(jdbc.queryForMap("select email, status, first_name, last_name from users where id = ?", id))
        .containsEntry("email", email)
        .containsEntry("status", "ACTIVE")
        .containsEntry("first_name", "Salma")
        .containsEntry("last_name", "Berrada");
    assertThat(audit(id)).containsExactly("ACCOUNT_REGISTERED", "OAUTH_LINKED", "LOGIN_SUCCESS");

    String bearer = "Bearer " + session.get("accessToken").asText();
    JsonNode me = body(mvc.perform(get("/api/v1/me").header("Authorization", bearer)).andExpect(status().isOk()));
    assertThat(me.at("/student/licenseCategory").asText()).isEqualTo("B");
    assertThat(me.at("/student/licenseCategoryLocked").asBoolean()).isFalse();

    login("jeton").andExpect(status().isOk()).andExpect(jsonPath("$.accountCreated").value(false));
  }

  @Test
  void unusableGoogleNamesAreReplacedInsteadOfBlockingTheRegistration() throws Exception {
    allow("jeton", subject, email, true, "x_2007", null);
    login("jeton")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.firstName").value("Élève"))
        .andExpect(jsonPath("$.user.lastName").value("À compléter"));
  }

  @Test
  void pendingRegistrationIsActivatedButItsPasswordNoLongerWorks() throws Exception {
    UUID id = user("STUDENT", "PENDING");
    login("jeton").andExpect(status().isOk()).andExpect(jsonPath("$.user.id").value(id.toString()));
    send("login", Map.of("identifier", email, "password", PASSWORD))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    assertThat(audit(id)).startsWith("ACCOUNT_ACTIVATED", "OAUTH_LINKED", "LOGIN_SUCCESS");
  }

  @ParameterizedTest
  @CsvSource({"DISABLED,ACCOUNT_DISABLED", "LOCKED,ACCOUNT_LOCKED"})
  void disabledOrLockedAccountIsRefused(String status, String code) throws Exception {
    UUID id = user("STUDENT", status);
    login("jeton").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(code));
    assertThat(links(id)).isZero();
    assertThat(audit(id)).containsExactly("LOGIN_REFUSED");
  }

  @Test
  void accountDisabledAfterTheLinkIsRefusedToo() throws Exception {
    UUID id = user("STUDENT", "ACTIVE");
    login("jeton").andExpect(status().isOk());
    jdbc.update("update users set status = 'DISABLED' where id = ?", id);
    login("jeton").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
  }

  @Test
  void temporaryLockAlsoAppliesToGoogle() throws Exception {
    UUID id = user("STUDENT", "ACTIVE");
    jdbc.update(
        "update users set failed_login_attempts = 5, locked_until = now() + interval '10 minutes' where id = ?", id);
    login("jeton").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));
  }

  @Test
  void adminStillNeedsTheTotpStep() throws Exception {
    UUID id = user("ADMIN", "ACTIVE");
    login("jeton")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mfaRequired").value(true))
        .andExpect(jsonPath("$.step").value("TOTP_ENROLLMENT"))
        .andExpect(jsonPath("$.challengeToken").isNotEmpty())
        .andExpect(jsonPath("$.accessToken").doesNotExist());
    jdbc.update("update users set totp_enabled = true, totp_secret = 'x' where id = ?", id);
    login("jeton").andExpect(jsonPath("$.step").value("TOTP"));
    assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where user_id = ?", Integer.class, id))
        .isZero();
  }

  @Test
  void refusedTokenOrUnverifiedEmailCreatesNothing() throws Exception {
    login("inconnu").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_OAUTH_TOKEN"));
    allow("jeton", subject, email, false, "Salma", "Berrada");
    login("jeton")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("OAUTH_EMAIL_NOT_VERIFIED"));
    login(" ").andExpect(status().isBadRequest());
    assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email)).isZero();
  }

  @Test
  void simultaneousFirstLoginsCreateOneAccount() throws Exception {
    var pool = Executors.newFixedThreadPool(4);
    try {
      var calls = new ArrayList<Callable<Integer>>();
      for (int i = 0; i < 4; i++) calls.add(() -> login("jeton").andReturn().getResponse().getStatus());
      for (var result : pool.invokeAll(calls)) assertThat(result.get()).isEqualTo(200);
    } finally {
      pool.shutdownNow();
    }
    assertThat(jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, email)).isEqualTo(1);
  }

  @Test
  void personalDataExportAndErasureCoverTheLink() throws Exception {
    UUID id = user("STUDENT", "ACTIVE");
    login("jeton").andExpect(status().isOk());
    assertThat(privacy.export(id).get("linkedAccounts").toString()).contains("GOOGLE", subject);
    privacy.erase(id, UUID.randomUUID());
    assertThat(links(id)).isZero();
    jdbc.update("update users set email = ? where id = ?", email, id); // pour le nettoyage
  }
}
