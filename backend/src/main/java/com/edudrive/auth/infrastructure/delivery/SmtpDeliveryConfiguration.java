package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.auth.domain.port.EmailChangeNotice;
import com.edudrive.auth.domain.port.OffHoursAlert;
import com.edudrive.users.domain.port.AccountDirectory;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/** Emails réels : edudrive.security.code.delivery=smtp. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "edudrive.security.code.delivery", havingValue = "smtp")
@EnableConfigurationProperties(SchoolMailProperties.class)
public class SmtpDeliveryConfiguration {

  @Bean
  MailTemplates schoolMailTemplates(SchoolMailProperties mail) {
    return new MailTemplates(mail.publicUrl().toString());
  }

  @Bean
  SchoolMailer schoolMailer(JavaMailSender smtp, SchoolSettingsService settings, SchoolMailProperties mail) {
    return new SchoolMailer(smtp, settings, mail.from());
  }

  @Bean
  CodeSender smtpCodeSender(SchoolMailer mailer, MailTemplates templates, Clock clock) {
    return new SmtpCodeSender(mailer, templates, new LogCodeSender(), clock);
  }

  @Bean
  EmailChangeNotice smtpEmailChangeNotice(SchoolMailer mailer, MailTemplates templates) {
    return change ->
        mailer.later(
            "EMAIL_CHANGED",
            () ->
                mailer.send(change.oldEmail(), school -> templates.emailChanged(change.firstName(), school)));
  }

  @Bean
  OffHoursAlert smtpOffHoursAlert(SchoolMailer mailer, MailTemplates templates, AccountDirectory accounts) {
    return new SmtpOffHoursAlert(mailer, templates, accounts);
  }
}
