package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.port.CodeSender.Channel;
import com.edudrive.auth.support.FakeCodeSender;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.users.application.service.StudentAccountService;
import com.edudrive.users.application.service.StudentAccountService.NewStudent;
import com.edudrive.users.domain.model.UserStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import({TestDatabaseGuard.class, FakeCodeSender.Config.class})
class RegistrationHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired FakeCodeSender sender;
  @Autowired StudentAccountService students;

  private String email;

  @BeforeEach
  void prepare() {
    sender.reset();
    email = "inscrit-" + UUID.randomUUID() + "@example.test";
  }

  @AfterEach
  void clean() {
    jdbc.update(
        "delete from audit_logs where entity_id in (select id::text from users where email = ?)",
        email);
    jdbc.update("delete from users where email = ?", email);
  }

  private ResultActions call(String action, Map<String, String> body) throws Exception {
    return mvc.perform(
        post("/api/v1/auth/" + action)
            .contentType("application/json")
            .content(json.writeValueAsString(body)));
  }

  private ResultActions register(String identifier, String password) throws Exception {
    return call(
        "register",
        Map.of(
            "identifier", identifier,
            "password", password,
            "firstName", " Sara ",
            "lastName", "Alami",
            "licenseCategory", "B"));
  }

  private ResultActions activate(String code, String password) throws Exception {
    return call("activate", Map.of("identifier", email, "code", code, "password", password));
  }

  private ResultActions login(String password) throws Exception {
    return call("login", Map.of("identifier", email, "password", password));
  }

  private String lastCode() {
    return sender.sent.get(sender.sent.size() - 1).code();
  }

  private static String otherThan(String code) {
    return code.equals("000000") ? "000001" : "000000";
  }

  /** Simule l'écoulement du temps en avançant l'expiration des codes déjà émis. */
  private void age(String interval) {
    jdbc.update(
        "update one_time_codes set expires_at = expires_at - cast(? as interval)"
            + " where user_id = (select id from users where email = ?)",
        interval,
        email);
  }

  private String accountStatus() {
    return jdbc.queryForObject("select status from users where email = ?", String.class, email);
  }

  @Test
  void registersThenActivatesAndOpensASession() throws Exception {
    register(email.toUpperCase(Locale.ROOT), PASSWORD)
        .andExpect(status().isAccepted());
    assertThat(accountStatus()).isEqualTo("PENDING");
    login(PASSWORD).andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVATED"));

    var message = sender.sent.get(0);
    assertThat(message.purpose()).isEqualTo(CodePurpose.ACTIVATION);
    assertThat(message.channel()).isEqualTo(Channel.EMAIL);
    assertThat(message.destination()).isEqualTo(email);
    assertThat(message.firstName()).isEqualTo("Sara");
    assertThat(message.code()).matches("\\d{6}");
    assertThat(message.toString()).doesNotContain(message.code());

    activate(message.code(), PASSWORD)
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.user.role").value("STUDENT"));
    assertThat(accountStatus()).isEqualTo("ACTIVE");
    login(PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
    assertThat(
            jdbc.queryForObject(
                "select license_category from student_profiles where user_id ="
                    + " (select id from users where email = ?)",
                String.class,
                email))
        .isEqualTo("B");

    activate(message.code(), PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
  }

  @Test
  void codeAndPasswordAreNeverStoredInClear() throws Exception {
    register(email, PASSWORD);
    var user = jdbc.queryForMap("select * from users where email = ?", email);
    var code =
        jdbc.queryForMap("select * from one_time_codes where user_id = ?", user.get("id"));
    assertThat(code.get("code_hash").toString()).hasSize(64).doesNotContain(lastCode());
    assertThat(user.get("password_hash").toString()).startsWith("$2a$12$");
    assertThat(
            jdbc.queryForList(
                    "select * from audit_logs where entity_id = ?", user.get("id").toString())
                .toString())
        .contains("ACCOUNT_REGISTERED")
        .doesNotContain(PASSWORD, email);
  }

  @Test
  void phoneRegistrationUsesSmsAndTheInternationalFormat() throws Exception {
    String digits = String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
    String phone = "+2126" + digits;
    try {
      register("06" + digits, PASSWORD);
      assertThat(sender.sent).hasSize(1);
      assertThat(sender.sent.get(0).channel()).isEqualTo(Channel.SMS);
      assertThat(sender.sent.get(0).destination()).isEqualTo(phone);
      call(
              "activate",
              Map.of("identifier", "06" + digits, "code", lastCode(), "password", PASSWORD))
          .andExpect(jsonPath("$.accessToken").isNotEmpty());
    } finally {
      jdbc.update(
          "delete from audit_logs where entity_id in (select id::text from users where phone = ?)",
          phone);
      jdbc.update("delete from users where phone = ?", phone);
    }
  }

  @Test
  void rejectsInvalidRegistrations() throws Exception {
    register(email, "secret")
        .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"))
        .andExpect(
            jsonPath("$.message")
                .value(
                    "Mot de passe trop faible. Il manque : 8 caractères minimum, une majuscule, un"
                        + " chiffre, un caractère spécial."));
    for (String wrong : new String[] {"pas-un-contact", "anas@gmail", "anas..b@gmail.com", "+33612345678", "0812345678"})
      register(wrong, PASSWORD)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("INVALID_IDENTIFIER"))
          .andExpect(jsonPath("$.fields.identifier").exists());
    for (var wrong : Map.of("firstName", "Anas2", "lastName", "@@").entrySet()) {
      var body = new java.util.HashMap<String, String>(Map.of("identifier", email, "password", PASSWORD,
          "firstName", "Sara", "lastName", "Alami", "licenseCategory", "B"));
      body.put(wrong.getKey(), wrong.getValue());
      call("register", body)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("INVALID_NAME"))
          .andExpect(jsonPath("$.fields." + wrong.getKey()).exists());
    }
    call(
            "register",
            Map.of(
                "identifier", email,
                "password", PASSWORD,
                "firstName", "Sara",
                "lastName", "Alami",
                "licenseCategory", "Z"))
        .andExpect(jsonPath("$.code").value("UNKNOWN_CATEGORY"));
    activate("12ab", PASSWORD).andExpect(jsonPath("$.fields.code").exists());
    assertThat(sender.sent).isEmpty();
  }

  @Test
  void fiveWrongCodesExhaustTheCode() throws Exception {
    register(email, PASSWORD);
    String code = lastCode();
    for (int i = 0; i < 5; i++)
      activate(otherThan(code), PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    activate(code, PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    assertThat(accountStatus()).isEqualTo("PENDING");

    age("61 seconds");
    call("activation-code", Map.of("identifier", email));
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void expiredCodeIsRefused() throws Exception {
    register(email, PASSWORD);
    age("15 minutes");
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
  }

  @Test
  void resendIsLimitedAndReplacesThePreviousCode() throws Exception {
    register(email, PASSWORD);
    String first = lastCode();
    call("activation-code", Map.of("identifier", email));
    assertThat(sender.sent).hasSize(1);

    for (int i = 0; i < 12; i++) {
      age("61 seconds");
      call("activation-code", Map.of("identifier", email));
    }
    assertThat(sender.sent).hasSize(10);
    if (!first.equals(lastCode()))
      activate(first, PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    age("1 day");
    call("activation-code", Map.of("identifier", email));
    assertThat(sender.sent).hasSize(11);
  }

  @Test
  void existingAccountIsNeitherRevealedNorModified() throws Exception {
    var created = register(email, PASSWORD);
    activate(lastCode(), PASSWORD);
    sender.sent.clear();

    var again = register(email, "Pirate123!");
    assertThat(again.andReturn().getResponse().getStatus())
        .isEqualTo(created.andReturn().getResponse().getStatus())
        .isEqualTo(202);
    assertThat(again.andReturn().getResponse().getContentAsString())
        .isEqualTo(created.andReturn().getResponse().getContentAsString());
    assertThat(sender.sent).isEmpty();
    login(PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  /** Un pirate préinscrit l'email d'une victime : le code seul n'active pas son mot de passe. */
  @Test
  void codeAloneCannotActivateSomeoneElsesPassword() throws Exception {
    register(email, "Pirate123!");
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));

    age("61 seconds");
    register(email, PASSWORD);
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
    login("Pirate123!").andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
  }

  @Test
  void simultaneousRegistrationsCreateOneAccountAndOneCode() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(3);
    try {
      Callable<Integer> attempt =
          () -> register(email, PASSWORD).andReturn().getResponse().getStatus();
      for (var result : pool.invokeAll(Collections.nCopies(3, attempt), 30, TimeUnit.SECONDS))
        assertThat(result.get()).isEqualTo(202);
    } finally {
      pool.shutdownNow();
    }
    assertThat(sender.sent).hasSize(1);
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void deliveryFailureKeepsTheRegistration() throws Exception {
    sender.broken = true;
    assertThat(register(email, PASSWORD).andReturn().getResponse().getStatus()).isEqualTo(202);
    sender.broken = false;
    age("61 seconds");
    call("activation-code", Map.of("identifier", email));
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  /** Inscription au guichet (§3.3.1) : compte utilisable tout de suite, sans code. */
  @Test
  void deskAccountCanBeActiveImmediately() throws Exception {
    students.create(
        new NewStudent(email, null, students.checkAndHash(PASSWORD), "Ali", "Guichet", "B"),
        UserStatus.ACTIVE);
    assertThat(sender.sent).isEmpty();
    login(PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  private String linkToken() {
    return sender.sent.get(sender.sent.size() - 1).linkToken();
  }

  private ResultActions openLink(String token) throws Exception {
    return mvc.perform(get("/api/v1/auth/activate/link").param("token", token));
  }

  @Test
  void theEmailLinkActivatesOnceAndShowsAPage() throws Exception {
    register(email, PASSWORD).andExpect(status().isAccepted());
    String token = linkToken();
    assertThat(sender.sent.get(0).toString()).doesNotContain(token);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from one_time_codes where link_hash = ? or code_hash = ?", Integer.class, token, token))
        .as("jeton jamais conservé en clair")
        .isZero();

    // Aperçu de lien d'une messagerie : rien ne se passe.
    mvc.perform(head("/api/v1/auth/activate/link").param("token", token)).andExpect(status().isOk());
    assertThat(accountStatus()).isEqualTo("PENDING");

    openLink(token)
        .andExpect(status().isOk())
        .andExpect(content().contentType("text/html;charset=UTF-8"))
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"))
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Compte activé")));
    assertThat(accountStatus()).isEqualTo("ACTIVE");

    openLink(token)
        .andExpect(status().isGone())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("déjà utilisé")));
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    login(PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void theEmailLinkExpiresWithTheCodeAndIsReplacedWithIt() throws Exception {
    register(email, PASSWORD);
    String first = linkToken();
    age("2 minutes");
    call("activation-code", Map.of("identifier", email)).andExpect(status().isAccepted());
    String second = linkToken();
    assertThat(second).isNotEqualTo(first);
    openLink(first).andExpect(status().isGone());
    age("15 minutes");
    openLink(second).andExpect(status().isGone());
    assertThat(accountStatus()).isEqualTo("PENDING");
  }

  @Test
  void usingTheCodeClosesTheLinkAndUnknownLinksAreRefused() throws Exception {
    register(email, PASSWORD);
    String token = linkToken();
    for (String bad : List.of("", "inconnu", "x".repeat(500), lastCode())) openLink(bad).andExpect(status().isGone());
    mvc.perform(get("/api/v1/auth/activate/link")).andExpect(status().isGone());
    assertThat(accountStatus()).isEqualTo("PENDING");
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.accessToken").isNotEmpty());
    openLink(token).andExpect(status().isGone());
  }

  /** Un tiers qui épuise les essais du code n'empêche pas le titulaire d'ouvrir son lien. */
  @Test
  void failedCodesDoNotBlockTheLink() throws Exception {
    register(email, PASSWORD);
    for (int i = 0; i < 6; i++) activate(otherThan(lastCode()), PASSWORD);
    activate(lastCode(), PASSWORD).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    openLink(linkToken()).andExpect(status().isOk());
    assertThat(accountStatus()).isEqualTo("ACTIVE");
  }

  @Test
  void aLinkOpenedTwiceAtOnceActivatesOnce() throws Exception {
    register(email, PASSWORD);
    String token = linkToken();
    var pool = Executors.newFixedThreadPool(2);
    try {
      Callable<Integer> open = () -> openLink(token).andReturn().getResponse().getStatus();
      var codes = new ArrayList<Integer>();
      for (var f : pool.invokeAll(List.of(open, open))) codes.add(f.get());
      assertThat(codes).containsExactlyInAnyOrder(200, 410);
    } finally {
      pool.shutdownNow();
    }
  }
}
