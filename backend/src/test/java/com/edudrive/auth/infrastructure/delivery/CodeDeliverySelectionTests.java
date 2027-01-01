package com.edudrive.auth.infrastructure.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.auth.domain.port.EmailChangeNotice;
import com.edudrive.auth.domain.port.OffHoursAlert;
import com.edudrive.users.domain.port.AccountDirectory;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;

/** edudrive.security.code.delivery choisit l'adaptateur. */
class CodeDeliverySelectionTests {
  private final ApplicationContextRunner context =
      new ApplicationContextRunner()
          .withUserConfiguration(LogCodeSender.class, SmtpDeliveryConfiguration.class)
          .withBean(JavaMailSender.class, () -> mock(JavaMailSender.class))
          .withBean(SchoolSettingsService.class, () -> mock(SchoolSettingsService.class))
          .withBean(AccountDirectory.class, () -> mock(AccountDirectory.class))
          .withBean(Clock.class, Clock::systemUTC);

  @Test
  void nothingByDefaultSoThatTheApiAnswers503() {
    context.run(c -> assertThat(c).doesNotHaveBean(CodeSender.class).doesNotHaveBean(OffHoursAlert.class));
    context
        .withPropertyValues("edudrive.security.code.delivery=")
        .run(c -> assertThat(c).doesNotHaveBean(CodeSender.class));
  }

  @Test
  void log() {
    context
        .withPropertyValues("edudrive.security.code.delivery=log")
        .run(
            c -> {
              assertThat(c).hasSingleBean(CodeSender.class).doesNotHaveBean(OffHoursAlert.class);
              assertThat(c.getBean(CodeSender.class)).isInstanceOf(LogCodeSender.class);
            });
  }

  @Test
  void smtp() {
    context
        .withPropertyValues("edudrive.security.code.delivery=smtp")
        .run(
            c -> {
              assertThat(c).hasSingleBean(CodeSender.class).hasSingleBean(OffHoursAlert.class)
                  .hasSingleBean(EmailChangeNotice.class);
              assertThat(c.getBean(CodeSender.class)).isInstanceOf(SmtpCodeSender.class);
            });
  }

  @Test
  void anInvalidSenderAddressIsReportedAtStartup() {
    context
        .withPropertyValues("edudrive.security.code.delivery=smtp", "edudrive.mail.from=pas une adresse")
        .run(c -> assertThat(c).hasFailed());
  }
}
