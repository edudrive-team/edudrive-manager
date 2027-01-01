package com.edudrive.users.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.port.CodeSender.Channel;
import com.edudrive.auth.support.FakeCodeSender;
import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.security.JwtService;
import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Invitations des comptes créés par l'école, et changements d'email ou de téléphone confirmés par code. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import({TestDatabaseGuard.class, FakeCodeSender.Config.class})
class ContactVerificationHttpTests extends PostgresTestSupport {
  private static final String PASSWORD = "Guichet123!";
  private static final String STUDENTS = "/api/v1/admin/students";
  private static final String STAFF = "/api/v1/admin/staff";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired JwtService jwt;
  @Autowired FakeCodeSender sender;

  private final List<UUID> created = new ArrayList<>();
  private UUID admin, secretary;
  private String email;

  @BeforeEach
  void prepare() {
    sender.reset();
    admin = insert("ADMIN");
    secretary = insert("SECRETARY");
    email = email();
  }

  @AfterEach
  void clean() {
    for (UUID id : created) {
      jdbc.update("delete from audit_logs where entity_id = ? or actor_id = ?", id.toString(), id);
      jdbc.update("delete from users where id = ?", id);
    }
  }

  private UUID insert(String role) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "insert into users (id, email, password_hash, first_name, last_name, role, status)"
            + " values (?, ?, 'x', 'Test', 'Contact', ?, 'ACTIVE')",
        id, id + "@contact.test", role);
    created.add(id);
    return id;
  }

  private static String email() {
    return "c-" + UUID.randomUUID() + "@contact.test";
  }

  private static String phone() {
    return "+2126" + String.format("%08d", Math.floorMod(UUID.randomUUID().hashCode(), 100_000_000));
  }

  private ResultActions as(UUID actor, MockHttpServletRequestBuilder request) throws Exception {
    var role = UserRole.valueOf(jdbc.queryForObject("select role from users where id = ?", String.class, actor));
    return mvc.perform(
        request.header("Authorization", "Bearer " + jwt.createAccessToken(new AuthenticatedUser(actor, role))));
  }

  private MockHttpServletRequestBuilder with(MockHttpServletRequestBuilder request, Object body) throws Exception {
    return request.contentType("application/json").content(json.writeValueAsString(body));
  }

  private JsonNode body(ResultActions result) throws Exception {
    return json.readTree(result.andReturn().getResponse().getContentAsString());
  }

  private Map<String, Object> person(String email, String phone) {
    var p = new HashMap<String, Object>();
    p.put("email", email);
    p.put("phone", phone);
    p.put("firstName", "Yasmine");
    p.put("lastName", "Alami");
    return p;
  }

  private UUID desk(String email, String phone) throws Exception {
    var p = person(email, phone);
    p.put("licenseCategory", "B");
    var student = body(as(secretary, with(post(STUDENTS), p)).andExpect(status().isCreated()));
    UUID id = UUID.fromString(student.get("id").asText());
    created.add(id);
    return id;
  }

  private UUID activeStudent(String email, String phone) throws Exception {
    UUID id = desk(email, phone);
    accept(sender.last().linkToken(), PASSWORD, PASSWORD).andExpect(status().isOk());
    sender.reset();
    return id;
  }

  private ResultActions accept(String token, String password, String confirmation) throws Exception {
    return mvc.perform(
        post("/api/v1/auth/invitation")
            .contentType("application/x-www-form-urlencoded")
            .param("token", token)
            .param("password", password)
            .param("confirmation", confirmation));
  }

  private ResultActions openInvitation(String token) throws Exception {
    return mvc.perform(get("/api/v1/auth/invitation").param("token", token));
  }

  private ResultActions auth(String action, Map<String, String> body) throws Exception {
    return mvc.perform(with(post("/api/v1/auth/" + action), body));
  }

  private ResultActions login(String identifier) throws Exception {
    return auth("login", Map.of("identifier", identifier, "password", PASSWORD));
  }

  private ResultActions changeStudent(UUID actor, UUID id, String email, String phone) throws Exception {
    var p = person(email, phone);
    p.put("expectedVersion", jdbc.queryForObject("select version from users where id = ?", Long.class, id));
    p.put("licenseCategory", "B");
    p.put("studentStatus", "ACTIVE");
    return as(actor, with(put(STUDENTS + "/" + id), p));
  }

  private ResultActions changeMe(UUID me, String email, String phone) throws Exception {
    return changeMe(me, email, phone, PASSWORD);
  }

  private ResultActions changeMe(UUID me, String email, String phone, String password) throws Exception {
    var p = person(email, phone);
    p.put("expectedVersion", jdbc.queryForObject("select version from users where id = ?", Long.class, me));
    if (password != null) p.put("currentPassword", password);
    return as(me, with(put("/api/v1/me"), p));
  }

  private ResultActions confirmMine(UUID me, String type, String code) throws Exception {
    return as(me, with(post("/api/v1/me/contacts/" + type + "/confirm"), Map.of("code", code)));
  }

  private String accountStatus(UUID id) {
    return jdbc.queryForObject("select status from users where id = ?", String.class, id);
  }

  private List<String> actions(UUID id) {
    return jdbc.queryForList(
        "select action from audit_logs where entity_id = ? order by seq", String.class, id.toString());
  }

  /** Vieillit les codes envoyés, pour passer le délai d'une minute ou la durée de validité. */
  private void age(UUID id, String interval) {
    jdbc.update(
        "update one_time_codes set expires_at = expires_at - cast(? as interval) where user_id = ?", interval, id);
  }

  private static String wrong(String code) {
    return code.equals("000000") ? "000001" : "000000";
  }

  // --- Invitations ---

  @Test
  void invitationLetsTheStudentChooseThePasswordOnce() throws Exception {
    UUID id = desk(email, null);
    var message = sender.last();
    assertThat(message.purpose()).isEqualTo(CodePurpose.INVITATION);
    assertThat(message.destination()).isEqualTo(email);
    assertThat(message.code()).isNull();
    String token = message.linkToken();
    assertThat(accountStatus(id)).isEqualTo("PENDING");

    openInvitation(token)
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(content().string(containsString("name=\"confirmation\"")));
    accept(token, PASSWORD, "Autre123!")
        .andExpect(status().isBadRequest())
        .andExpect(content().string(containsString("sont différents")));
    accept(token, "faible", "faible")
        .andExpect(status().isBadRequest())
        .andExpect(content().string(containsString("trop faible")));
    assertThat(accountStatus(id)).isEqualTo("PENDING");

    accept(token, PASSWORD, PASSWORD).andExpect(status().isOk()).andExpect(content().string(containsString("Compte activé")));
    assertThat(accountStatus(id)).isEqualTo("ACTIVE");
    login(email).andExpect(jsonPath("$.accessToken").isNotEmpty());

    accept(token, "Pirate123!", "Pirate123!").andExpect(status().isGone());
    openInvitation(token).andExpect(status().isGone());
    for (String bad : List.of("", "inconnu", "x".repeat(300))) openInvitation(bad).andExpect(status().isGone());
    login(email).andExpect(status().isOk());
    assertThat(actions(id)).startsWith("STUDENT_CREATED", "INVITATION_SENT", "ACCOUNT_ACTIVATED");
  }

  @Test
  void theSecretaryResendsTheInvitationAndTheOldLinkDies() throws Exception {
    UUID id = desk(email, null);
    String first = sender.last().linkToken();
    as(secretary, post(STUDENTS + "/" + id + "/invitation"))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("CODE_RECENTLY_SENT"));
    age(id, "2 minutes");
    as(secretary, post(STUDENTS + "/" + id + "/invitation"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accountStatus").value("PENDING"))
        .andExpect(jsonPath("$.invitedAt").isNotEmpty());
    String second = sender.last().linkToken();
    openInvitation(first).andExpect(status().isGone());

    age(id, "6 days");
    openInvitation(second).andExpect(status().isOk());
    age(id, "1 day");
    openInvitation(second).andExpect(status().isGone());

    as(secretary, post(STUDENTS + "/" + id + "/invitation")).andExpect(status().isOk());
    accept(sender.last().linkToken(), PASSWORD, PASSWORD).andExpect(status().isOk());
    as(secretary, post(STUDENTS + "/" + id + "/invitation"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("NOT_PENDING"));
    assertThat(actions(id)).filteredOn("INVITATION_SENT"::equals).hasSize(3);
  }

  @Test
  void aWrongAddressIsCorrectedAndOnlyTheNewOneReceivesAWorkingLink() throws Exception {
    UUID id = desk(email, null);
    String lost = sender.last().linkToken(), right = email();
    changeStudent(secretary, id, right, null).andExpect(jsonPath("$.email").value(right));
    assertThat(sender.last().destination()).isEqualTo(right);
    openInvitation(lost).andExpect(status().isGone());
    accept(sender.last().linkToken(), PASSWORD, PASSWORD).andExpect(status().isOk());
    login(right).andExpect(status().isOk());
  }

  @Test
  void aPhoneOnlyAccountIsInvitedByPhone() throws Exception {
    String phone = phone();
    desk(null, phone);
    assertThat(sender.last().channel()).isEqualTo(Channel.SMS);
    assertThat(sender.last().destination()).isEqualTo(phone);
    accept(sender.last().linkToken(), PASSWORD, PASSWORD).andExpect(status().isOk());
    login(phone).andExpect(status().isOk());
  }

  @Test
  void staffIsInvitedTooAndCannotBeActivatedByHand() throws Exception {
    var p = person(email, null);
    p.put("role", "SECRETARY");
    UUID id = UUID.fromString(body(as(admin, with(post(STAFF), p)).andExpect(status().isCreated())).get("id").asText());
    created.add(id);
    String link = sender.last().linkToken();
    as(secretary, post(STAFF + "/" + id + "/invitation")).andExpect(status().isForbidden());

    String statusPath = "/api/v1/admin/accounts/" + id + "/status";
    as(admin, with(put(statusPath), Map.of("status", "ACTIVE")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_VERIFIED"));
    // Désactiver puis réactiver ne contourne pas la vérification.
    as(admin, with(put(statusPath), Map.of("status", "DISABLED"))).andExpect(status().isNoContent());
    openInvitation(link).andExpect(status().isGone());
    as(admin, with(put(statusPath), Map.of("status", "ACTIVE"))).andExpect(status().isNoContent());
    assertThat(accountStatus(id)).isEqualTo("PENDING");

    accept(link, PASSWORD, PASSWORD).andExpect(status().isOk());
    login(email).andExpect(jsonPath("$.accessToken").isNotEmpty());
    as(admin, with(put(statusPath), Map.of("status", "DISABLED"))).andExpect(status().isNoContent());
    as(admin, with(put(statusPath), Map.of("status", "ACTIVE"))).andExpect(status().isNoContent());
    assertThat(accountStatus(id)).isEqualTo("ACTIVE");
  }

  /** Une inscription en ligne avec le contact d'un compte invité ne réécrit pas le dossier. */
  @Test
  void onlineRegistrationCannotTakeOverAnInvitedAccount() throws Exception {
    UUID id = desk(email, null);
    age(id, "2 minutes");
    auth("register", Map.of("identifier", email, "password", "Pirate123!", "firstName", "Pirate", "lastName", "Pirate",
            "licenseCategory", "A"))
        .andExpect(status().isAccepted());
    assertThat(sender.last().purpose()).isEqualTo(CodePurpose.INVITATION);
    assertThat(jdbc.queryForObject("select first_name from users where id = ?", String.class, id)).isEqualTo("Yasmine");
    auth("activation-code", Map.of("identifier", email)).andExpect(status().isAccepted());
    assertThat(sender.sent).extracting(m -> m.purpose()).doesNotContain(CodePurpose.ACTIVATION);
  }

  @Test
  void twoSimultaneousAcceptancesActivateOnce() throws Exception {
    desk(email, null);
    String token = sender.last().linkToken();
    var pool = Executors.newFixedThreadPool(2);
    try {
      Callable<Integer> send = () -> accept(token, PASSWORD, PASSWORD).andReturn().getResponse().getStatus();
      var codes = new ArrayList<Integer>();
      for (var f : pool.invokeAll(List.of(send, send))) codes.add(f.get());
      assertThat(codes).containsExactlyInAnyOrder(200, 410);
    } finally {
      pool.shutdownNow();
    }
  }

  // --- Changement d'email ou de téléphone ---

  @Test
  void aNewEmailWaitsForItsCodeThenTheOldOneIsWarned() throws Exception {
    UUID me = activeStudent(email, null);
    String next = email();
    changeMe(me, next, null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(email))
        .andExpect(jsonPath("$.pendingEmail").value(next));
    assertThat(sender.last().destination()).isEqualTo(next);
    assertThat(sender.last().purpose()).isEqualTo(CodePurpose.EMAIL_CHANGE);
    String code = sender.last().code();

    // Tant que ce n'est pas confirmé : connexion et envois par l'ancien contact.
    login(email).andExpect(status().isOk());
    login(next).andExpect(status().isUnauthorized());
    auth("password-reset/request", Map.of("identifier", next)).andExpect(status().isAccepted());
    auth("password-reset/request", Map.of("identifier", email)).andExpect(status().isAccepted());
    assertThat(sender.last().destination()).isEqualTo(email);
    String resetCode = sender.last().code();
    assertThat(sender.emailChanges).isEmpty();

    confirmMine(me, "EMAIL", wrong(code))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_CODE"));
    confirmMine(me, "EMAIL", code)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(next))
        .andExpect(jsonPath("$.pendingEmail").doesNotExist());
    login(next).andExpect(status().isOk());
    login(email).andExpect(status().isUnauthorized());
    assertThat(sender.emailChanges).singleElement().satisfies(c -> assertThat(c.oldEmail()).isEqualTo(email));
    // Le code de réinitialisation envoyé à l'ancienne adresse ne sert plus.
    auth("password-reset/confirm", Map.of("identifier", next, "code", resetCode, "newPassword", "Pirate123!"))
        .andExpect(status().isBadRequest());
    assertThat(actions(me))
        .containsSubsequence(
            "CONTACT_CHANGE_REQUESTED", "CONTACT_CODE_SENT", "CONTACT_CHANGE_FAILED", "CONTACT_CHANGE_CONFIRMED");
  }

  @Test
  void theSecretaryChangesAPhoneAndTypesTheCodeGivenAtTheDesk() throws Exception {
    String phone = phone();
    UUID id = activeStudent(email, null);
    changeStudent(secretary, id, email, phone)
        .andExpect(jsonPath("$.phone").doesNotExist())
        .andExpect(jsonPath("$.pendingPhone").value(phone));
    assertThat(sender.last().channel()).isEqualTo(Channel.SMS);
    String path = STUDENTS + "/" + id + "/contacts/PHONE";
    String first = sender.last().code();
    as(secretary, post(path + "/code")).andExpect(status().isTooManyRequests());
    age(id, "2 minutes");
    as(secretary, post(path + "/code")).andExpect(status().isAccepted());
    if (!first.equals(sender.last().code()))
      as(secretary, with(post(path + "/confirm"), Map.of("code", first))).andExpect(status().isBadRequest());
    as(secretary, with(post(path + "/confirm"), Map.of("code", sender.last().code())))
        .andExpect(jsonPath("$.phone").value(phone));
    login(phone).andExpect(status().isOk());
    assertThat(sender.emailChanges).isEmpty();
  }

  /** Inscription avec les deux contacts : l'email active le compte, le téléphone se confirme ensuite. */
  @Test
  void theSecondContactGivenAtTheDeskIsConfirmedAfterwards() throws Exception {
    String phone = phone();
    UUID id = desk(email, phone);
    assertThat(sender.sent).hasSize(1);
    as(secretary, post(STUDENTS + "/" + id + "/contacts/PHONE/code"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_VERIFIED"));
    accept(sender.last().linkToken(), PASSWORD, PASSWORD).andExpect(status().isOk());
    login(phone).andExpect(status().isUnauthorized());
    as(id, post("/api/v1/me/contacts/PHONE/code")).andExpect(status().isAccepted());
    confirmMine(id, "PHONE", sender.last().code()).andExpect(jsonPath("$.phone").value(phone));
    login(phone).andExpect(status().isOk());
  }

  @Test
  void aCodeOnlyConfirmsTheAddressThatReceivedIt() throws Exception {
    UUID me = activeStudent(email, null);
    changeMe(me, email(), null);
    String firstCode = sender.last().code(), target = email();
    changeMe(me, target, null).andExpect(jsonPath("$.pendingEmail").value(target));
    if (!firstCode.equals(sender.last().code()))
      confirmMine(me, "EMAIL", firstCode).andExpect(status().isBadRequest());
    // Autre modification du profil : la demande en cours et son code restent valables.
    int sent = sender.sent.size();
    changeMe(me, null, null).andExpect(jsonPath("$.pendingEmail").value(target));
    assertThat(sender.sent).hasSize(sent);
    confirmMine(me, "EMAIL", sender.last().code()).andExpect(jsonPath("$.email").value(target));
  }

  @Test
  void fiveWrongCodesCloseTheCodeAndExpiryToo() throws Exception {
    UUID me = activeStudent(email, null);
    changeMe(me, email(), null);
    String code = sender.last().code();
    for (int i = 0; i < 5; i++) confirmMine(me, "EMAIL", wrong(code)).andExpect(status().isBadRequest());
    confirmMine(me, "EMAIL", code).andExpect(jsonPath("$.code").value("INVALID_CODE"));
    age(me, "2 minutes");
    as(me, post("/api/v1/me/contacts/EMAIL/code")).andExpect(status().isAccepted());
    age(me, "15 minutes");
    confirmMine(me, "EMAIL", sender.last().code()).andExpect(status().isBadRequest());
    as(me, get("/api/v1/me")).andExpect(jsonPath("$.email").value(email));
  }

  @Test
  void aChangeIsCancelledAndUsedContactsAreRefused() throws Exception {
    UUID me = activeStudent(email, null);
    changeMe(me, email(), null);
    String code = sender.last().code();
    as(me, delete("/api/v1/me/contacts/EMAIL")).andExpect(jsonPath("$.pendingEmail").doesNotExist());
    confirmMine(me, "EMAIL", code).andExpect(jsonPath("$.code").value("NO_PENDING_CONTACT"));
    assertThat(actions(me)).contains("CONTACT_CHANGE_CANCELLED");

    changeMe(me, admin + "@contact.test", null)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONTACT_ALREADY_USED"));
    // Pris par quelqu'un d'autre entre la demande et la confirmation.
    String wanted = email();
    changeMe(me, wanted, null);
    String late = sender.last().code();
    activeStudentKeepingMessages(wanted);
    confirmMine(me, "EMAIL", late).andExpect(status().isConflict());
    login(email).andExpect(status().isOk());
  }

  private void activeStudentKeepingMessages(String email) {
    UUID id = insert("STUDENT");
    jdbc.update("update users set email = ? where id = ?", email, id);
  }

  @Test
  void theLastConfirmedContactCannotBeRemoved() throws Exception {
    String phone = phone();
    UUID me = activeStudent(email, null);
    changeMe(me, "", phone)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONTACT_NOT_CONFIRMED"));
    changeMe(me, null, phone).andExpect(status().isOk());
    confirmMine(me, "PHONE", sender.last().code()).andExpect(status().isOk());
    changeMe(me, "", null).andExpect(jsonPath("$.email").doesNotExist());
    assertThat(sender.emailChanges).hasSize(1);
    login(phone).andExpect(status().isOk());
  }

  // --- Mot de passe exigé dans le profil ---

  private int failures(UUID id) {
    return jdbc.queryForObject("select failed_login_attempts from users where id = ?", Integer.class, id);
  }

  @Test
  void theProfileAsksForTheCurrentPasswordToChangeOrRemoveAContact() throws Exception {
    String phone = phone(), next = email();
    UUID me = activeStudent(email, null);
    as(me, get("/api/v1/me")).andExpect(jsonPath("$.hasPassword").value(true));
    for (String change : List.of(next, ""))
      changeMe(me, change, phone, null)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("PASSWORD_REQUIRED"));
    changeMe(me, next, null, "Faux1234!")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"))
        .andExpect(jsonPath("$.fields.currentPassword").exists());
    assertThat(sender.sent).isEmpty();
    assertThat(failures(me)).isEqualTo(1);

    changeMe(me, next, null).andExpect(status().isOk()).andExpect(jsonPath("$.pendingEmail").value(next));
    assertThat(failures(me)).isZero();
    // Le reste du profil, et une demande déjà faite, ne redemandent rien.
    changeMe(me, null, null, null).andExpect(status().isOk());
    changeMe(me, next, null, null).andExpect(status().isOk());
    assertThat(actions(me)).containsSubsequence("REAUTHENTICATION_FAILED", "CONTACT_CHANGE_REQUESTED");
    assertThat(
            jdbc.queryForObject(
                "select count(*) from audit_logs where entity_id = ? and (old_values::text || new_values::text) like '%Faux1234%'",
                Integer.class, me.toString()))
        .isZero();
  }

  @Test
  void profileAndLoginShareTheSameAttempts() throws Exception {
    UUID me = activeStudent(email, null);
    for (int i = 0; i < 2; i++)
      auth("login", Map.of("identifier", email, "password", "Faux1234!")).andExpect(status().isUnauthorized());
    for (int i = 0; i < 2; i++)
      changeMe(me, email(), null, "Faux1234!").andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
    changeMe(me, email(), null, "Faux1234!")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));
    // Bloqué des deux côtés, même avec le bon mot de passe ; la session ouverte reste utilisable.
    changeMe(me, email(), null).andExpect(status().isTooManyRequests());
    login(email).andExpect(status().isUnauthorized());
    as(me, get("/api/v1/me")).andExpect(status().isOk()).andExpect(jsonPath("$.pendingEmail").doesNotExist());
    assertThat(actions(me)).contains("ACCOUNT_LOCKED").doesNotContain("CONTACT_CHANGE_REQUESTED");
  }

  private ResultActions changePassword(UUID me, String current, String next) throws Exception {
    return as(me, with(put("/api/v1/me/password"), Map.of("currentPassword", current, "newPassword", next)));
  }

  @Test
  void passwordChangeSharesItsAttemptsWithLoginAndProfile() throws Exception {
    UUID me = activeStudent(email, null);
    changePassword(me, "Faux1234!", "Nouveau456?").andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
    assertThat(failures(me)).isEqualTo(1);
    // Le bon mot de passe remet le compteur à zéro, même si le nouveau est refusé.
    changePassword(me, PASSWORD, "faible").andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
    assertThat(failures(me)).isZero();

    auth("login", Map.of("identifier", email, "password", "Faux1234!")).andExpect(status().isUnauthorized());
    changeMe(me, email(), null, "Faux1234!").andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
    for (int i = 0; i < 2; i++)
      changePassword(me, "Faux1234!", "Nouveau456?").andExpect(status().isBadRequest());
    changePassword(me, "Faux1234!", "Nouveau456?")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TEMPORARILY_LOCKED"));
    changePassword(me, PASSWORD, "Nouveau456?").andExpect(status().isTooManyRequests());
    changeMe(me, email(), null).andExpect(status().isTooManyRequests());
    login(email).andExpect(status().isUnauthorized());

    assertThat(
            jdbc.queryForList(
                "select new_values->>'reason' from audit_logs where entity_id = ?"
                    + " and action = 'PASSWORD_CHANGE_FAILED' order by seq",
                String.class, me.toString()))
        .containsExactly("BAD_PASSWORD", "BAD_PASSWORD", "BAD_PASSWORD", "BAD_PASSWORD", "TEMPORARILY_LOCKED");
    assertThat(actions(me)).contains("ACCOUNT_LOCKED").doesNotContain("PASSWORD_CHANGED");
    assertThat(
            jdbc.queryForObject(
                "select count(*) from audit_logs where entity_id = ?"
                    + " and concat(old_values, new_values) similar to '%(Faux1234|Nouveau456|Guichet123)%'",
                Integer.class, me.toString()))
        .isZero();
  }

  @Test
  void simultaneousPasswordChangesAreAllCounted() throws Exception {
    UUID me = activeStudent(email, null);
    var pool = Executors.newFixedThreadPool(8);
    try {
      var calls = new ArrayList<Callable<Integer>>();
      for (int i = 0; i < 8; i++)
        calls.add(() -> changePassword(me, "Faux1234!", "Nouveau456?").andReturn().getResponse().getStatus());
      var codes = new ArrayList<Integer>();
      for (var f : pool.invokeAll(calls)) codes.add(f.get());
      assertThat(codes).filteredOn(c -> c == 400).hasSize(4);
      assertThat(codes).filteredOn(c -> c == 429).hasSize(4);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void theDeskNeedsNoPasswordButLeavesATrace() throws Exception {
    UUID id = activeStudent(email, null);
    changeStudent(secretary, id, email(), null).andExpect(status().isOk());
    assertThat(
            jdbc.queryForList(
                "select actor_id from audit_logs where entity_id = ? and action = 'CONTACT_CHANGE_REQUESTED'",
                UUID.class, id.toString()))
        .containsExactly(secretary);
  }

  /** L'écran du personnel n'est pas un moyen d'éviter le mot de passe de son propre profil. */
  @Test
  void ownContactIsNotChangedFromTheStaffScreen() throws Exception {
    var p = person(email(), null);
    p.put("expectedVersion", 0);
    as(admin, with(put(STAFF + "/" + admin), p))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("OWN_CONTACT_IN_PROFILE"));
    p.put("email", admin + "@contact.test");
    as(admin, with(put(STAFF + "/" + admin), p)).andExpect(status().isOk());
  }

  @Test
  void staffContactsFollowTheSameRuleAndOthersCannotConfirmThem() throws Exception {
    UUID instructor = insert("INSTRUCTOR");
    String next = email();
    var p = person(next, null);
    p.put("expectedVersion", 0);
    as(admin, with(put(STAFF + "/" + instructor), p))
        .andExpect(jsonPath("$.email").value(instructor + "@contact.test"))
        .andExpect(jsonPath("$.pendingEmail").value(next));
    String code = sender.last().code();
    confirmMine(secretary, "EMAIL", code).andExpect(jsonPath("$.code").value("NO_PENDING_CONTACT"));
    as(secretary, with(post(STAFF + "/" + instructor + "/contacts/EMAIL/confirm"), Map.of("code", code)))
        .andExpect(status().isForbidden());
    as(secretary, with(post(STUDENTS + "/" + instructor + "/contacts/EMAIL/confirm"), Map.of("code", code)))
        .andExpect(status().isNotFound());
    confirmMine(instructor, "EMAIL", code).andExpect(jsonPath("$.email").value(next));
  }
}
