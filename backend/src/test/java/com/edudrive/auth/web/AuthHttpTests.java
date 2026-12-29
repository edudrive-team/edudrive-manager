package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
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

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class AuthHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";

  /** Coût BCrypt minimal : le compte de test est créé vite, la vérification reste réelle. */
  private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;

  private UUID id;
  private String email;
  private String phone;

  @BeforeEach
  void createUser() {
    id = UUID.randomUUID();
    email = "eleve-" + id + "@example.test";
    phone = "+2126" + String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
    jdbc.update(
        "insert into users (id, email, phone, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, ?, 'Sara', 'Test', 'STUDENT', 'ACTIVE')",
        id,
        email,
        phone,
        PASSWORD_HASH);
  }

  @AfterEach
  void deleteUser() {
    jdbc.update("delete from audit_logs where entity_id = ?", id.toString());
    jdbc.update("delete from users where id = ?", id);
  }

  private List<String> auditActions() {
    return jdbc.queryForList(
        "select action from audit_logs where entity_id = ? order by occurred_at, seq",
        String.class,
        id.toString());
  }

  private void failLogin(int times) throws Exception {
    for (int i = 0; i < times; i++)
      login(email, "Mauvais123!").andExpect(status().isUnauthorized());
  }

  private ResultActions call(String action, Map<String, String> body) throws Exception {
    return mvc.perform(
        post("/api/v1/auth/" + action)
            .contentType("application/json")
            .content(json.writeValueAsString(body)));
  }

  private ResultActions login(String identifier, String password) throws Exception {
    return call("login", Map.of("identifier", identifier, "password", password));
  }

  private ResultActions refresh(String token) throws Exception {
    return call("refresh", Map.of("refreshToken", token));
  }

  private JsonNode body(ResultActions result) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private String openSession() throws Exception {
    return body(login(email, PASSWORD).andExpect(status().isOk())).get("refreshToken").asText();
  }

  @Test
  void loginReturnsUsableTokensAndNoSecret() throws Exception {
    var result =
        login(email, PASSWORD)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andExpect(jsonPath("$.user.id").value(id.toString()))
            .andExpect(jsonPath("$.user.role").value("STUDENT"));
    assertThat(result.andReturn().getResponse().getContentAsString()).doesNotContain("$2a$");
    assertThat(jwt.authenticate(body(result).get("accessToken").asText()))
        .contains(new AuthenticatedUser(id, UserRole.STUDENT));
  }

  @Test
  void emailIgnoresCaseAndPhoneIgnoresSeparators() throws Exception {
    login(" " + email.toUpperCase(Locale.ROOT) + " ", PASSWORD).andExpect(status().isOk());
    String local = "0" + phone.substring(4);
    login(local.substring(0, 2) + " " + local.substring(2, 6) + "-" + local.substring(6), PASSWORD)
        .andExpect(status().isOk());
  }

  @Test
  void wrongPasswordAndUnknownAccountAreIndistinguishable() throws Exception {
    var wrong = login(email, "Mauvais123!").andExpect(status().isUnauthorized());
    var unknown = login("inconnu@example.test", PASSWORD).andExpect(status().isUnauthorized());
    assertThat(body(wrong)).isEqualTo(body(unknown));
    assertThat(body(wrong).get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
  }

  @ParameterizedTest
  @CsvSource({
    "PENDING,ACCOUNT_NOT_ACTIVATED",
    "DISABLED,ACCOUNT_DISABLED",
    "LOCKED,ACCOUNT_LOCKED"
  })
  void inactiveAccountIsRefusedOnlyWithTheRightPassword(String state, String code)
      throws Exception {
    jdbc.update("update users set status = ? where id = ?", state, id);
    login(email, PASSWORD)
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value(code));
    login(email, "Mauvais123!").andExpect(status().isUnauthorized());
  }

  @Test
  void invalidBodyIsRejected() throws Exception {
    call("login", Map.of("identifier", email))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
        .andExpect(jsonPath("$.fields.password").exists());
    mvc.perform(post("/api/v1/auth/login").contentType("application/json").content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
  }

  @Test
  void onlyTheHashOfTheRefreshTokenIsStored() throws Exception {
    String token = openSession();
    String stored =
        jdbc.queryForObject(
            "select token_hash from refresh_tokens where user_id = ?", String.class, id);
    assertThat(stored).hasSize(64).isNotEqualTo(token);
  }

  @Test
  void refreshRotatesAndReuseClosesEverySession() throws Exception {
    String first = openSession();
    String otherDevice = openSession();
    String second = body(refresh(first).andExpect(status().isOk())).get("refreshToken").asText();
    assertThat(second).isNotEqualTo(first);

    refresh(first)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    refresh(second).andExpect(status().isUnauthorized());
    refresh(otherDevice).andExpect(status().isUnauthorized());
  }

  @Test
  void concurrentRefreshSucceedsOnlyOnce() throws Exception {
    String token = openSession();
    var start = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      Callable<Integer> attempt =
          () -> {
            start.await();
            return refresh(token).andReturn().getResponse().getStatus();
          };
      var a = pool.submit(attempt);
      var b = pool.submit(attempt);
      start.countDown();
      assertThat(List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS)))
          .containsExactlyInAnyOrder(200, 401);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void expiredAndUnknownRefreshTokensAreRefused() throws Exception {
    String token = openSession();
    jdbc.update(
        "update refresh_tokens set expires_at = now() - interval '1 second' where user_id = ?", id);
    refresh(token).andExpect(status().isUnauthorized());
    refresh("inconnu").andExpect(status().isUnauthorized());
  }

  @Test
  void refreshReloadsRoleAndStatus() throws Exception {
    String token = openSession();
    jdbc.update("update users set role = 'SECRETARY' where id = ?", id);
    var renewed = body(refresh(token).andExpect(status().isOk()));
    assertThat(jwt.authenticate(renewed.get("accessToken").asText()))
        .contains(new AuthenticatedUser(id, UserRole.SECRETARY));

    jdbc.update("update users set status = 'DISABLED' where id = ?", id);
    refresh(renewed.get("refreshToken").asText())
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
  }

  @Test
  void logoutClosesOnlyThisSessionAndCanBeRepeated() throws Exception {
    String token = openSession();
    String otherDevice = openSession();
    for (int i = 0; i < 2; i++)
      call("logout", Map.of("refreshToken", token)).andExpect(status().isNoContent());
    refresh(otherDevice).andExpect(status().isOk());
    refresh(token).andExpect(status().isUnauthorized());
  }

  @Test
  void fiveFailuresBlockEvenTheRightPasswordWithTheSameAnswer() throws Exception {
    failLogin(4);
    var fifth = login(email, "Mauvais123!").andExpect(status().isUnauthorized());
    var blocked = login(email, PASSWORD).andExpect(status().isUnauthorized());
    assertThat(body(blocked)).isEqualTo(body(fifth));
    assertThat(auditActions())
        .containsExactlyInAnyOrder(
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "LOGIN_FAILED",
            "ACCOUNT_LOCKED",
            "LOGIN_FAILED");
    Double minutes =
        jdbc.queryForObject(
            "select extract(epoch from locked_until - now()) / 60 from users where id = ?",
            Double.class,
            id);
    assertThat(minutes).isBetween(14.0, 15.0);
  }

  @Test
  void loginWorksAgainAfterTheLockAndResetsTheCounter() throws Exception {
    failLogin(5);
    jdbc.update("update users set locked_until = now() - interval '1 second' where id = ?", id);
    login(email, PASSWORD).andExpect(status().isOk());
    assertThat(
            jdbc.queryForMap(
                "select failed_login_attempts, locked_until from users where id = ?", id))
        .containsEntry("failed_login_attempts", 0)
        .containsEntry("locked_until", null);
  }

  @Test
  void aSuccessResetsTheCounter() throws Exception {
    failLogin(4);
    login(email, PASSWORD).andExpect(status().isOk());
    failLogin(4);
    login(email, PASSWORD).andExpect(status().isOk());
  }

  @Test
  void concurrentFailuresAreAllCounted() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(5);
    try {
      Callable<Integer> attempt =
          () -> login(email, "Mauvais123!").andReturn().getResponse().getStatus();
      for (var result : pool.invokeAll(Collections.nCopies(5, attempt), 30, TimeUnit.SECONDS))
        assertThat(result.get()).isEqualTo(401);
    } finally {
      pool.shutdownNow();
    }
    login(email, PASSWORD).andExpect(status().isUnauthorized());
  }

  @Test
  void blockingLoginDoesNotCloseAnOpenSession() throws Exception {
    String token = openSession();
    failLogin(5);
    refresh(token).andExpect(status().isOk());
  }

  @Test
  void auditKeepsAuthorAndAddressButNoSecret() throws Exception {
    String token = openSession();
    call("logout", Map.of("refreshToken", token));
    call("logout", Map.of("refreshToken", token));
    refresh(token);
    failLogin(1);

    assertThat(auditActions())
        .containsExactly("LOGIN_SUCCESS", "LOGOUT", "REFRESH_TOKEN_REUSED", "LOGIN_FAILED");
    var rows =
        jdbc.queryForList("select * from audit_logs where entity_id = ?", id.toString());
    assertThat(rows).allSatisfy(row -> assertThat(row.get("actor_ip")).isEqualTo("127.0.0.1"));
    assertThat(rows)
        .filteredOn(row -> List.of("LOGIN_SUCCESS", "LOGOUT").contains(row.get("action")))
        .allSatisfy(row -> assertThat(row.get("actor_id")).isEqualTo(id));
    assertThat(rows)
        .filteredOn(row -> "LOGIN_FAILED".equals(row.get("action")))
        .allSatisfy(row -> assertThat(row.get("actor_id")).isNull());
    assertThat(rows.toString()).doesNotContain(token, PASSWORD, "Mauvais123!", email);
  }

  @Test
  void unknownAccountIsAuditedWithoutTheTypedIdentifier() throws Exception {
    String ip = "203.0.113." + ThreadLocalRandom.current().nextInt(1, 255);
    String typed = "inconnu-" + UUID.randomUUID() + "@example.test";
    mvc.perform(
            post("/api/v1/auth/login")
                .with(
                    request -> {
                      request.setRemoteAddr(ip);
                      return request;
                    })
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("identifier", typed, "password", "x"))))
        .andExpect(status().isUnauthorized());
    var rows = jdbc.queryForList("select * from audit_logs where actor_ip = ?", ip);
    jdbc.update("delete from audit_logs where actor_ip = ?", ip);
    assertThat(rows).hasSize(1);
    assertThat(rows.toString()).contains("LOGIN_FAILED", "UNKNOWN_ACCOUNT").doesNotContain(typed);
  }

  /** Sans fournisseur M4 ni mode démo : refus explicite plutôt qu'un compte impossible à activer. */
  @Test
  void registrationIsUnavailableWithoutCodeSender() throws Exception {
    String other = "autre-" + id + "@example.test";
    call(
            "register",
            Map.of(
                "identifier", other,
                "password", PASSWORD,
                "firstName", "Ali",
                "lastName", "Test",
                "licenseCategory", "B"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("CODE_DELIVERY_UNAVAILABLE"));
    assertThat(
            jdbc.queryForObject("select count(*) from users where email = ?", Integer.class, other))
        .isZero();
  }

  @Test
  void passwordResetIsUnavailableWithoutCodeSender() throws Exception {
    call("password-reset/request", Map.of("identifier", email))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("CODE_DELIVERY_UNAVAILABLE"));
  }
}
