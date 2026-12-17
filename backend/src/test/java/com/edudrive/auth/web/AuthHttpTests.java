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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class AuthHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired PasswordEncoder passwords;
  @Autowired JwtService jwt;

  private UUID id;
  private String email;
  private String phone;

  @BeforeEach
  void createUser() {
    id = UUID.randomUUID();
    email = "eleve-" + id + "@example.test";
    phone = "06" + String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
    jdbc.update(
        "insert into users (id, email, phone, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, ?, 'Sara', 'Test', 'STUDENT', 'ACTIVE')",
        id,
        email,
        phone,
        passwords.encode(PASSWORD));
  }

  @AfterEach
  void deleteUser() {
    jdbc.update("delete from users where id = ?", id);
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
    login(phone.substring(0, 2) + " " + phone.substring(2, 6) + "-" + phone.substring(6), PASSWORD)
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
}
