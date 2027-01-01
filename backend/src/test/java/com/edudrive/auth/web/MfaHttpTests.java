package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.model.Base32;
import com.edudrive.auth.domain.model.Totp;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Connexion de l'administrateur avec TOTP obligatoire (cahier §3.4.1), de bout en bout. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class MfaHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";
  private static final String HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;

  private final List<UUID> users = new ArrayList<>();

  /** Compte admin activé (TOTP) : secret, pas de temps de l'activation et codes de secours. */
  private record Enrolled(UUID id, byte[] secret, long step, List<String> recoveryCodes, JsonNode session) {}

  private UUID user(String role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, ?, 'Test', 'Mfa', ?, 'ACTIVE')",
        id, email(id), HASH, role);
    users.add(id);
    return id;
  }

  private static String email(UUID id) {
    return id + "@mfa.test";
  }

  @AfterEach
  void clean() {
    for (UUID u : users) {
      jdbc.update("delete from refresh_tokens where user_id = ?", u);
      jdbc.update("delete from audit_logs where entity_id = ? or actor_id = ?", u.toString(), u);
      jdbc.update("delete from users where id = ?", u);
    }
  }

  private ResultActions post(String path, Object body) throws Exception {
    return mvc.perform(withJson(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path), body));
  }

  private MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder b, Object body) throws Exception {
    return b.contentType("application/json").content(json.writeValueAsString(body));
  }

  private JsonNode body(ResultActions r) throws Exception {
    return json.readTree(r.andReturn().getResponse().getContentAsString());
  }

  private ResultActions login(UUID id) throws Exception {
    return post("/api/v1/auth/login", Map.of("identifier", email(id), "password", PASSWORD));
  }

  private String challenge(UUID id) throws Exception {
    return body(login(id).andExpect(status().isOk())).get("challengeToken").asText();
  }

  private ResultActions verify(String challenge, String code) throws Exception {
    return post("/api/v1/auth/login/totp", Map.of("challengeToken", challenge, "code", code));
  }

  private static String code(byte[] secret, long step) {
    return Totp.code(secret, step, Totp.DIGITS);
  }

  private Enrolled enrolledAdmin() throws Exception {
    UUID id = user("ADMIN");
    String token = challenge(id);
    var enrollment = body(post("/api/v1/auth/totp/enrollment", Map.of("challengeToken", token)).andExpect(status().isOk()));
    byte[] secret = Base32.decode(enrollment.get("secret").asText());
    long step = Totp.stepAt(Instant.now());
    var done = body(post("/api/v1/auth/totp/enrollment/confirm", Map.of("challengeToken", token, "code", code(secret, step)))
        .andExpect(status().isOk()));
    var codes = new ArrayList<String>();
    done.get("recoveryCodes").forEach(c -> codes.add(c.asText()));
    return new Enrolled(id, secret, step, codes, done.get("session"));
  }

  private List<String> actions(UUID id) {
    return jdbc.queryForList(
        "select action from audit_logs where entity_id = ? order by occurred_at, seq", String.class, id.toString());
  }

  @Test
  void firstAdminLoginRequiresEnrollmentBeforeAnySession() throws Exception {
    UUID admin = user("ADMIN");
    var first = body(login(admin).andExpect(status().isOk()));
    assertThat(first.get("mfaRequired").asBoolean()).isTrue();
    assertThat(first.get("step").asText()).isEqualTo("TOTP_ENROLLMENT");
    assertThat(first.get("expiresIn").asLong()).isEqualTo(300);
    assertThat(first.has("accessToken")).isFalse();
    assertThat(first.has("refreshToken")).isFalse();
    String token = first.get("challengeToken").asText();

    // Ce jeton ne sert qu'à l'activation, pas à la vérification d'un code.
    verify(token, "123456").andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));

    var enrollment = body(post("/api/v1/auth/totp/enrollment", Map.of("challengeToken", token)).andExpect(status().isOk()));
    assertThat(enrollment.get("otpauthUri").asText()).startsWith("otpauth://totp/EduDrive%20Manager:");
    String qr = enrollment.get("qrCode").asText();
    assertThat(qr).startsWith("data:image/png;base64,");
    var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(qr.substring(qr.indexOf(',') + 1))));
    assertThat(image.getWidth()).isGreaterThanOrEqualTo(200);

    byte[] secret = Base32.decode(enrollment.get("secret").asText());
    post("/api/v1/auth/totp/enrollment/confirm", Map.of("challengeToken", token, "code", "000000"))
        .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOTP_CODE"));

    var done = body(post("/api/v1/auth/totp/enrollment/confirm",
            Map.of("challengeToken", token, "code", code(secret, Totp.stepAt(Instant.now())))).andExpect(status().isOk()));
    assertThat(done.get("recoveryCodes")).hasSize(10);
    String access = done.get("session").get("accessToken").asText();
    mvc.perform(get("/api/v1/admin/audit-logs").header("Authorization", "Bearer " + access)).andExpect(status().isOk());

    // Usage unique : le jeton d'étape ne rouvre pas de session.
    post("/api/v1/auth/totp/enrollment/confirm", Map.of("challengeToken", token, "code", "000000"))
        .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));
    assertThat(actions(admin)).containsSubsequence("LOGIN_SUCCESS", "TOTP_FAILED", "TOTP_ENROLLED", "MFA_VERIFIED");
  }

  @Test
  void enrolledAdminGetsASessionOnlyWithAFreshCodeOrARecoveryCode() throws Exception {
    var admin = enrolledAdmin();
    var again = body(login(admin.id()).andExpect(status().isOk()));
    assertThat(again.get("step").asText()).isEqualTo("TOTP");
    String token = again.get("challengeToken").asText();

    verify(token, "000000").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_TOTP_CODE"));
    // Le code de l'activation a déjà servi : refusé (rejeu).
    verify(token, code(admin.secret(), admin.step())).andExpect(status().isUnauthorized());
    var session = body(verify(token, code(admin.secret(), admin.step() + 1)).andExpect(status().isOk()));
    assertThat(session.get("accessToken").asText()).isNotBlank();
    assertThat(session.get("user").get("role").asText()).isEqualTo("ADMIN");
    verify(token, code(admin.secret(), admin.step() + 1)).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_MFA_CHALLENGE"));

    // Téléphone perdu : un code de secours, une seule fois.
    String recovery = admin.recoveryCodes().get(0);
    verify(challenge(admin.id()), recovery).andExpect(status().isOk());
    verify(challenge(admin.id()), recovery).andExpect(status().isUnauthorized());
    assertThat(actions(admin.id())).contains("RECOVERY_CODE_USED");
    assertThat(jdbc.queryForObject(
            "select count(*) from audit_logs where entity_id = ? and action = 'MFA_VERIFIED'", Integer.class,
            admin.id().toString())).isEqualTo(3);
  }

  @Test
  void badCodesCountTowardTheLockEvenAcrossNewPasswordLogins() throws Exception {
    var admin = enrolledAdmin();
    String token = challenge(admin.id());
    for (int i = 0; i < 4; i++) verify(token, "000000").andExpect(status().isUnauthorized());
    // Un nouveau mot de passe correct ne remet pas le compteur à zéro pour l'admin.
    String other = challenge(admin.id());
    verify(other, "000000").andExpect(status().isUnauthorized());

    verify(other, code(admin.secret(), admin.step() + 1)).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));
    login(admin.id()).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    assertThat(actions(admin.id())).contains("ACCOUNT_LOCKED");
  }

  private ResultActions regenerate(Enrolled admin, String code) throws Exception {
    return mvc.perform(
        withJson(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/me/totp/recovery-codes"),
                Map.of("code", code))
            .header("Authorization", "Bearer " + admin.session().get("accessToken").asText()));
  }

  @Test
  void replacingRecoveryCodesSharesTheSameAttempts() throws Exception {
    var admin = enrolledAdmin();
    for (int i = 0; i < 2; i++) verify(challenge(admin.id()), "000000").andExpect(status().isUnauthorized());
    for (int i = 0; i < 2; i++)
      regenerate(admin, "000000").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOTP_CODE"));
    regenerate(admin, "000000")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));
    regenerate(admin, code(admin.secret(), admin.step() + 1)).andExpect(status().isTooManyRequests());
    login(admin.id()).andExpect(status().isUnauthorized());
    assertThat(actions(admin.id())).contains("ACCOUNT_LOCKED").doesNotContain("RECOVERY_CODES_REGENERATED");
  }

  @Test
  void wrongRecoveryCodesAndWrongEnrollmentCodesLockToo() throws Exception {
    var admin = enrolledAdmin();
    String token = challenge(admin.id());
    for (int i = 0; i < 5; i++) verify(token, "AAAA-AAA" + (i + 2)).andExpect(status().isUnauthorized());
    verify(token, admin.recoveryCodes().get(0)).andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));

    String first = challenge(user("ADMIN"));
    post("/api/v1/auth/totp/enrollment", Map.of("challengeToken", first)).andExpect(status().isOk());
    var body = Map.of("challengeToken", first, "code", "000000");
    for (int i = 0; i < 4; i++)
      post("/api/v1/auth/totp/enrollment/confirm", body).andExpect(jsonPath("$.code").value("INVALID_TOTP_CODE"));
    for (int i = 0; i < 2; i++)
      post("/api/v1/auth/totp/enrollment/confirm", body).andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));
  }

  /** Envoyés ensemble, les codes ne sont pas examinés au-delà du cinquième. */
  @Test
  void simultaneousCodesDoNotGetMoreAttempts() throws Exception {
    var admin = enrolledAdmin();
    String token = challenge(admin.id());
    var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
    try {
      var calls = new ArrayList<java.util.concurrent.Callable<Integer>>();
      for (int i = 0; i < 16; i++) calls.add(() -> verify(token, "000000").andReturn().getResponse().getStatus());
      for (var f : pool.invokeAll(calls)) assertThat(f.get()).isEqualTo(401);
    } finally {
      pool.shutdownNow();
    }
    assertThat(actions(admin.id())).filteredOn("TOTP_FAILED"::equals).hasSize(5);
  }

  @Test
  void otherRolesAreUnchanged() throws Exception {
    for (String role : List.of("SECRETARY", "INSTRUCTOR", "STUDENT")) {
      var s = body(login(user(role)).andExpect(status().isOk()));
      assertThat(s.get("accessToken").asText()).isNotBlank();
      assertThat(s.has("mfaRequired")).isFalse();
    }
  }

  @Test
  void resetByAnotherAdminClosesSessionsAndRefreshNeedsAnActiveTotp() throws Exception {
    var admin = enrolledAdmin();
    String refresh = admin.session().get("refreshToken").asText();
    var next = body(post("/api/v1/auth/refresh", Map.of("refreshToken", refresh)).andExpect(status().isOk()));
    refresh = next.get("refreshToken").asText();

    String other = jwt.createAccessToken(new AuthenticatedUser(user("ADMIN"), UserRole.ADMIN));
    String self = jwt.createAccessToken(new AuthenticatedUser(admin.id(), UserRole.ADMIN));
    String secretary = jwt.createAccessToken(new AuthenticatedUser(user("SECRETARY"), UserRole.SECRETARY));
    String path = "/api/v1/admin/accounts/" + admin.id() + "/totp/reset";

    mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
            .header("Authorization", "Bearer " + secretary)).andExpect(status().isForbidden());
    mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
            .header("Authorization", "Bearer " + self))
        .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SELF_TOTP_RESET"));
    mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
            .header("Authorization", "Bearer " + other)).andExpect(status().isNoContent());

    post("/api/v1/auth/refresh", Map.of("refreshToken", refresh)).andExpect(status().isUnauthorized());
    assertThat(body(login(admin.id())).get("step").asText()).isEqualTo("TOTP_ENROLLMENT");
  }

  @Test
  void refreshIsRefusedForAnAdminWhoseTotpWasRemoved() throws Exception {
    var admin = enrolledAdmin();
    // Retrait direct en base, sans fermer les sessions : le rafraîchissement doit quand même refuser.
    jdbc.update("update users set totp_enabled = false where id = ?", admin.id());
    post("/api/v1/auth/refresh", Map.of("refreshToken", admin.session().get("refreshToken").asText()))
        .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("TOTP_REQUIRED"));
  }

  @Test
  void adminCanSeeStatusAndReplaceRecoveryCodes() throws Exception {
    var admin = enrolledAdmin();
    String bearer = "Bearer " + admin.session().get("accessToken").asText();
    mvc.perform(get("/api/v1/me/totp").header("Authorization", bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enabled").value(true))
        .andExpect(jsonPath("$.remainingRecoveryCodes").value(10));

    mvc.perform(withJson(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/me/totp/recovery-codes"),
                Map.of("code", "000000")).header("Authorization", bearer))
        .andExpect(status().isBadRequest());
    var fresh = body(mvc.perform(withJson(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/me/totp/recovery-codes"),
                Map.of("code", code(admin.secret(), admin.step() + 1))).header("Authorization", bearer))
        .andExpect(status().isOk()));
    assertThat(fresh.get("recoveryCodes")).hasSize(10);
    // Les anciens codes ne valent plus.
    verify(challenge(admin.id()), admin.recoveryCodes().get(0)).andExpect(status().isUnauthorized());
    verify(challenge(admin.id()), fresh.get("recoveryCodes").get(0).asText()).andExpect(status().isOk());
  }
}
