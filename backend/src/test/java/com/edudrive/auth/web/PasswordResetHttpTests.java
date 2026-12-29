package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.support.FakeCodeSender;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.application.service.StudentAccountService.NewStudent;
import com.edudrive.users.domain.model.UserStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
@Import({TestDatabaseGuard.class, FakeCodeSender.Config.class})
class PasswordResetHttpTests extends PostgresTestSupport {
  private static final String OLD = "Ancien123!";
  private static final String NEW = "Nouveau456?";
  private static final String OLD_HASH = new BCryptPasswordEncoder(4).encode(OLD);

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired FakeCodeSender sender;
  @Autowired StudentAccountService students;

  private UUID id;
  private String email;

  @BeforeEach
  void createActiveStudent() {
    sender.reset();
    email = "oubli-" + UUID.randomUUID() + "@example.test";
    id =
        students
            .create(new NewStudent(email, null, OLD_HASH, "Sara", "Test", "B"), UserStatus.ACTIVE)
            .id();
  }

  @AfterEach
  void clean() {
    jdbc.update("delete from audit_logs where entity_id = ?", id.toString());
    jdbc.update("delete from users where id = ?", id);
  }

  private ResultActions call(String action, Map<String, String> body) throws Exception {
    return mvc.perform(
        post("/api/v1/auth/" + action)
            .contentType("application/json")
            .content(json.writeValueAsString(body)));
  }

  private ResultActions request() throws Exception {
    return call("password-reset/request", Map.of("identifier", email));
  }

  private ResultActions confirm(String code, String password) throws Exception {
    return call(
        "password-reset/confirm",
        Map.of("identifier", email, "code", code, "newPassword", password));
  }

  private ResultActions login(String password) throws Exception {
    return call("login", Map.of("identifier", email, "password", password));
  }

  private String refreshTokenOf(ResultActions result) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString())
        .get("refreshToken")
        .asText();
  }

  private static String otherThan(String code) {
    return code.equals("000000") ? "000001" : "000000";
  }

  @Test
  void resetChangesThePasswordAndClosesEverySession() throws Exception {
    String session = refreshTokenOf(login(OLD).andExpect(status().isOk()));
    request().andExpect(status().isAccepted());
    assertThat(sender.sent).singleElement().satisfies(m -> {
      assertThat(m.purpose()).isEqualTo(CodePurpose.PASSWORD_RESET);
      assertThat(m.destination()).isEqualTo(email);
    });

    confirm(sender.lastCode(), NEW).andExpect(status().isNoContent());

    login(OLD).andExpect(status().isUnauthorized());
    login(NEW).andExpect(status().isOk());
    call("refresh", Map.of("refreshToken", session)).andExpect(status().isUnauthorized());
    confirm(sender.lastCode(), "Encore789!").andExpect(jsonPath("$.code").value("INVALID_CODE"));
  }

  @Test
  void resetLiftsATemporaryLock() throws Exception {
    for (int i = 0; i < 5; i++) login("Mauvais123!");
    login(OLD).andExpect(status().isUnauthorized());
    request();
    confirm(sender.lastCode(), NEW).andExpect(status().isNoContent());
    login(NEW).andExpect(status().isOk());
  }

  @ParameterizedTest
  @ValueSource(strings = {"PENDING", "DISABLED", "LOCKED", "UNKNOWN"})
  void onlyActiveAccountsReceiveACodeButTheAnswerNeverChanges(String state) throws Exception {
    String expected =
        request().andReturn().getResponse().getContentAsString();
    sender.reset();
    jdbc.update("update one_time_codes set expires_at = now() - interval '1 day' where user_id = ?", id);

    if (state.equals("UNKNOWN")) email = "inconnu-" + UUID.randomUUID() + "@example.test";
    else jdbc.update("update users set status = ? where id = ?", state, id);

    var result = request().andExpect(status().isAccepted());
    assertThat(result.andReturn().getResponse().getContentAsString()).isEqualTo(expected);
    assertThat(sender.sent).isEmpty();
  }

  @Test
  void weakPasswordDoesNotUseUpAnAttempt() throws Exception {
    request();
    String code = sender.lastCode();
    for (int i = 0; i < 6; i++)
      confirm(code, "faible").andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
    confirm(code, NEW).andExpect(status().isNoContent());
  }

  @Test
  void fiveWrongCodesExhaustTheCode() throws Exception {
    request();
    String code = sender.lastCode();
    for (int i = 0; i < 5; i++)
      confirm(otherThan(code), NEW).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    confirm(code, NEW).andExpect(status().isBadRequest());
    login(OLD).andExpect(status().isOk());
  }

  @Test
  void anActivationCodeCannotResetAPassword() throws Exception {
    request();
    jdbc.update("update one_time_codes set purpose = 'ACTIVATION' where user_id = ?", id);
    confirm(sender.lastCode(), NEW).andExpect(jsonPath("$.code").value("INVALID_CODE"));
  }

  @Test
  void auditTracesTheResetWithoutSecrets() throws Exception {
    request();
    String code = sender.lastCode();
    confirm(otherThan(code), NEW);
    confirm(code, NEW);
    var rows =
        jdbc.queryForList(
            "select action, actor_id, new_values::text as v from audit_logs"
                + " where entity_id = ? order by occurred_at, seq",
            id.toString());
    assertThat(rows)
        .extracting(r -> r.get("action"))
        .containsExactly("PASSWORD_RESET_FAILED", "PASSWORD_RESET");
    assertThat(rows.get(1).get("actor_id")).isEqualTo(id);
    assertThat(rows.toString()).doesNotContain(code, NEW, email);
  }
}
