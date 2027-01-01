package com.edudrive.auth.infrastructure.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.administration.domain.model.OpeningHours;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.auth.domain.model.CodePurpose;
import com.edudrive.auth.domain.port.CodeSender.Channel;
import com.edudrive.auth.domain.port.CodeSender.CodeMessage;
import com.edudrive.auth.domain.port.OffHoursAlert.Login;
import com.edudrive.users.domain.model.UserRole;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MailTemplatesTests {
  private static final Instant NOW = Instant.parse("2027-01-04T10:00:00Z");

  private final MailTemplates templates = new MailTemplates("https://api.atlas.test/");

  private static SchoolSettings school(String name, String address) {
    return new SchoolSettings(name, address, "+212522112233", null, new OpeningHours(Map.of()), Set.of(), 120, 14,
        List.of(), List.of(), NOW, null, 0);
  }

  private static CodeMessage message(CodePurpose purpose, String firstName) {
    return new CodeMessage(purpose, Channel.EMAIL, "sara+test@exemple.ma", firstName, "042137",
        purpose == CodePurpose.ACTIVATION || purpose == CodePurpose.INVITATION ? "jeton-de-test" : null,
        NOW.plusSeconds(purpose == CodePurpose.INVITATION ? 7 * 86_400 : 900));
  }

  @Test
  void activationShowsTheCodeTheLinkAndTheValidity() {
    var mail = templates.code(message(CodePurpose.ACTIVATION, "Sara"), school("Auto-école Atlas", "Rabat"), NOW);
    String link = "https://api.atlas.test/api/v1/auth/activate/link?token=jeton-de-test";

    assertThat(mail.subject()).isEqualTo("Activez votre compte - Auto-école Atlas").doesNotContain("042137");
    assertThat(mail.html())
        .contains(">042137<", "Auto-école Atlas", "Rabat", "15 minutes", "Bonjour", "Sara", "#163b69")
        .contains("href=\"" + link + "\"")
        .startsWith("<!DOCTYPE html>")
        .doesNotContain(" th:", "${");
    assertThat(mail.text())
        .contains("Bonjour Sara,", "042137", link, "15 minutes", "Auto-école Atlas", "Rabat", "+212522112233")
        .doesNotContain("<", "[(", "[#", "[/]");
  }

  @Test
  void passwordResetHasNoLink() {
    var mail = templates.code(message(CodePurpose.PASSWORD_RESET, "Sara"), school("Atlas", null), NOW.plusSeconds(840));
    assertThat(mail.html()).contains(">042137<", "1 minute<").doesNotContain("href=", "Rabat");
    assertThat(mail.text()).contains("042137", "1 minute").doesNotContain("http");
  }

  @Test
  void invitationHasOnlyALinkValidForDays() {
    var mail = templates.code(message(CodePurpose.INVITATION, "Sara"), school("Atlas", null), NOW);
    String link = "https://api.atlas.test/api/v1/auth/invitation?token=jeton-de-test";
    assertThat(mail.subject()).isEqualTo("Votre compte EduDrive vous attend - Atlas");
    assertThat(mail.html()).contains("href=\"" + link + "\"", "7 jours", "Atlas", "#163b69").doesNotContain("042137", "${");
    assertThat(mail.text()).contains("Bonjour Sara,", link, "7 jours").doesNotContain("042137", "[(", "<");
  }

  @Test
  void contactChangeAndItsNotice() {
    var code = templates.code(message(CodePurpose.EMAIL_CHANGE, "Sara"), school("Atlas", null), NOW);
    assertThat(code.subject()).startsWith("Confirmez votre nouvel email");
    assertThat(code.html()).contains(">042137<", "15 minutes").doesNotContain("href=");
    assertThat(code.text()).contains("042137", "15 minutes");
    var notice = templates.emailChanged("Sara", school("Atlas", null));
    assertThat(notice.subject()).isEqualTo("Votre email a été modifié - Atlas");
    assertThat(notice.html()).contains("Sara", "a été modifié", "Contactez").doesNotContain("${", "href=");
    assertThat(notice.text()).contains("Sara", "a été modifié").doesNotContain("[(");
  }

  @Test
  void offHoursLoginNamesTheAccountAndTheTime() {
    var mail =
        templates.offHours(
            new Login("Nadia Tazi", UserRole.SECRETARY, LocalDateTime.of(2027, 1, 4, 22, 5)), school("Atlas", null));
    assertThat(mail.html()).contains("Nadia Tazi", "secrétariat", "lundi 4 janvier 2027 à 22h05");
    assertThat(mail.text()).contains("Nadia Tazi", "secrétariat", "lundi 4 janvier 2027 à 22h05");
  }

  /** Le prénom vient d'un formulaire public : il ne doit pas pouvoir ajouter de HTML. */
  @Test
  void namesAreEscapedInHtml() {
    var mail =
        templates.code(message(CodePurpose.ACTIVATION, "<a href='http://pirate'>x</a>"), school("A & B", null), NOW);
    assertThat(mail.html()).contains("&lt;a href=", "A &amp; B").doesNotContain("<a href='http://pirate'");
  }
}
