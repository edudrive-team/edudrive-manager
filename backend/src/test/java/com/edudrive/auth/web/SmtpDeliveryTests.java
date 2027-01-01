package com.edudrive.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.port.OffHoursAlert;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetup;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** De l'inscription au message reçu par un vrai serveur SMTP (GreenMail). */
@SpringBootTest(
    properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}",
        "edudrive.security.code.delivery=smtp",
        "edudrive.mail.from=ecole@atlas.test"
    })
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class SmtpDeliveryTests extends PostgresTestSupport {
  private static final String PASSWORD = "Secret123!";

  @RegisterExtension
  static final GreenMailExtension SMTP =
      new GreenMailExtension(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP)).withPerMethodLifecycle(false);

  @DynamicPropertySource
  static void smtpServer(DynamicPropertyRegistry registry) {
    registry.add("spring.mail.host", () -> "127.0.0.1");
    registry.add("spring.mail.port", () -> SMTP.getSmtp().getPort());
  }

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired OffHoursAlert offHours;

  private String email;

  @BeforeEach
  void prepare() throws Exception {
    SMTP.purgeEmailFromAllMailboxes();
    email = "smtp-" + UUID.randomUUID() + "@example.test";
  }

  @AfterEach
  void clean() {
    jdbc.update("delete from audit_logs where entity_id in (select id::text from users where email = ?)", email);
    jdbc.update("delete from users where email = ?", email);
  }

  private ResultActions call(String action, Map<String, String> body) throws Exception {
    return mvc.perform(
        post("/api/v1/auth/" + action).contentType("application/json").content(json.writeValueAsString(body)));
  }

  /** Prochain message pour cette adresse ; index à partir de 1. */
  private MimeMessage received(int index) {
    assertThat(SMTP.waitForIncomingEmail(10_000, index)).as("email reçu").isTrue();
    return Arrays.stream(SMTP.getReceivedMessages())
        .filter(m -> GreenMailUtil.getAddressList(recipients(m)).contains(email))
        .skip(index - 1L)
        .findFirst()
        .orElseThrow();
  }

  private static jakarta.mail.Address[] recipients(MimeMessage m) {
    try {
      return m.getRecipients(Message.RecipientType.TO);
    } catch (jakarta.mail.MessagingException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Parties texte puis HTML (mixed > related > alternative). */
  private static String[] parts(MimeMessage message) throws Exception {
    Object content = message.getContent();
    while (!((MimeMultipart) content).getContentType().startsWith("multipart/alternative"))
      content = ((MimeMultipart) content).getBodyPart(0).getContent();
    var alternative = (MimeMultipart) content;
    Object html = alternative.getBodyPart(1).getContent();
    if (html instanceof MimeMultipart related) html = related.getBodyPart(0).getContent();
    return new String[] {(String) alternative.getBodyPart(0).getContent(), (String) html};
  }

  private static String codeIn(String text) {
    var found = Pattern.compile("\\b\\d{6}\\b").matcher(text);
    assertThat(found.find()).isTrue();
    return found.group();
  }

  @Test
  void registrationThenActivationThenPasswordReset() throws Exception {
    call("register", Map.of("identifier", email, "password", PASSWORD, "firstName", "Sara", "lastName", "Alami",
            "licenseCategory", "B"))
        .andExpect(status().isAccepted());

    String school = jdbc.queryForObject("select name from school_settings", String.class);
    var activation = received(1);
    assertThat(activation.getSubject()).isEqualTo("Activez votre compte - " + school);
    assertThat(activation.getFrom()[0].toString()).contains("ecole@atlas.test");
    var parts = parts(activation);
    String code = codeIn(parts[0]);
    assertThat(parts[1]).contains("<html", ">" + code + "<", "15 minutes");
    var link = Pattern.compile("/api/v1/auth/activate/link\\?token=[\\w-]+").matcher(parts[0]);
    assertThat(link.find()).isTrue();
    assertThat(parts[1]).contains(link.group() + "\"");
    mvc.perform(get(link.group())).andExpect(status().isOk());
    mvc.perform(
            post("/api/v1/auth/activate/link")
                .param("token", link.group().replaceFirst(".*=", ""))
                .param("password", PASSWORD)
                .contentType("application/x-www-form-urlencoded"))
        .andExpect(status().isOk());
    // Le lien a consommé le code du même email.
    call("activate", Map.of("identifier", email, "code", code, "password", PASSWORD))
        .andExpect(status().isBadRequest());
    call("login", Map.of("identifier", email, "password", PASSWORD)).andExpect(status().isOk());

    call("password-reset/request", Map.of("identifier", email)).andExpect(status().isAccepted());
    var reset = received(2);
    assertThat(reset.getSubject()).startsWith("Réinitialisation de votre mot de passe");
    call("password-reset/confirm",
            Map.of("identifier", email, "code", codeIn(parts(reset)[0]), "newPassword", "Nouveau123!"))
        .andExpect(status().isNoContent());
  }

  @Test
  void activeAdministratorsReceiveTheOffHoursAlert() throws Exception {
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Nora', 'Admin', 'ADMIN', 'ACTIVE')",
        UUID.randomUUID(), email);
    offHours.raise(new OffHoursAlert.Login("Nadia Tazi", UserRole.SECRETARY, LocalDateTime.of(2027, 1, 4, 22, 5)));
    // La base de test peut contenir d'autres administrateurs : on attend le message de celui-ci.
    long deadline = System.nanoTime() + 10_000_000_000L;
    while (Arrays.stream(SMTP.getReceivedMessages())
            .noneMatch(m -> GreenMailUtil.getAddressList(recipients(m)).contains(email))
        && System.nanoTime() < deadline) Thread.sleep(50);
    var alert = received(1);
    assertThat(alert.getSubject()).startsWith("Connexion hors horaires");
    assertThat(parts(alert)[0]).contains("Nadia Tazi", "lundi 4 janvier 2027 à 22h05");
  }

  @Test
  void theActivationPageIsPublicAndRunsNoInlineScript() throws Exception {
    mvc.perform(get("/activation.html"))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.allOf(
            org.hamcrest.Matchers.containsString("script-src 'self'"),
            org.hamcrest.Matchers.containsString("activation.js"))));
    mvc.perform(get("/activation.js")).andExpect(status().isOk());
  }
}
