package com.edudrive.auth.infrastructure.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.users.domain.port.AccountDirectory;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.mail.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Le profil gmail, lu dans les vrais fichiers de configuration. Aucun email n'est envoyé. */
class GmailProfileTests {
  private final ApplicationContextRunner context =
      new ApplicationContextRunner()
          .withInitializer(new ConfigDataApplicationContextInitializer())
          .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class))
          .withUserConfiguration(LogCodeSender.class, SmtpDeliveryConfiguration.class)
          .withBean(SchoolSettingsService.class, () -> mock(SchoolSettingsService.class))
          .withBean(AccountDirectory.class, () -> mock(AccountDirectory.class))
          .withBean(Clock.class, Clock::systemUTC)
          .withPropertyValues(
              "spring.profiles.active=gmail",
              "SMTP_USERNAME=ecole@example.com",
              "SMTP_PASSWORD=mot-de-passe-de-test",
              "MAIL_FROM=contact@example.com");

  @Test
  void sendsThroughGmailWithStartTls() {
    context
        // Réglages restés d'un autre serveur : le profil ne doit pas les suivre.
        .withPropertyValues(
            "CODE_DELIVERY=log", "SMTP_HOST=localhost", "SMTP_PORT=1025", "SMTP_AUTH=false", "SMTP_STARTTLS=false")
        .run(
            c -> {
              assertThat(c).hasSingleBean(CodeSender.class);
              assertThat(c.getBean(CodeSender.class)).isInstanceOf(SmtpCodeSender.class);
              assertThat(c.getBean(SchoolMailProperties.class).from()).isEqualTo("contact@example.com");

              var smtp = c.getBean(JavaMailSenderImpl.class);
              assertThat(smtp.getHost()).isEqualTo("smtp.gmail.com");
              assertThat(smtp.getPort()).isEqualTo(587);
              assertThat(smtp.getUsername()).isEqualTo("ecole@example.com");
              assertThat(smtp.getPassword()).isEqualTo("mot-de-passe-de-test");
              assertThat(smtp.getJavaMailProperties())
                  .containsEntry("mail.smtp.auth", "true")
                  .containsEntry("mail.smtp.starttls.enable", "true")
                  .containsEntry("mail.smtp.starttls.required", "true");
            });
  }

  @Test
  void aMissingSenderAddressIsReportedAtStartup() {
    context.withPropertyValues("MAIL_FROM=").run(c -> assertThat(c).hasFailed());
  }
}
