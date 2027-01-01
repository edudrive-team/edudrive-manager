package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.auth.domain.port.CodeSender.CodeMessage;
import com.edudrive.auth.domain.port.OffHoursAlert.Login;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Emails rendus par Thymeleaf depuis templates/mail : une version HTML et une version texte. Moteur
 * propre à M1, pour ne pas activer de vues HTML dans l'API.
 */
class MailTemplates {
  record Mail(String subject, String html, String text) {}

  private static final DateTimeFormatter WHEN =
      DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'à' HH'h'mm", Locale.FRENCH);

  private final TemplateEngine html = engine(TemplateMode.HTML, ".html");
  private final TemplateEngine text = engine(TemplateMode.TEXT, ".txt");
  private final String publicUrl;

  MailTemplates(String publicUrl) {
    this.publicUrl = publicUrl.replaceAll("/+$", "");
  }

  private static TemplateEngine engine(TemplateMode mode, String suffix) {
    var resolver = new ClassLoaderTemplateResolver();
    resolver.setPrefix("templates/mail/");
    resolver.setSuffix(suffix);
    resolver.setTemplateMode(mode);
    resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
    var engine = new TemplateEngine();
    engine.setTemplateResolver(resolver);
    return engine;
  }

  Mail code(CodeMessage m, SchoolSettings school, Instant now) {
    var values = new HashMap<String, Object>();
    values.put("firstName", m.firstName());
    values.put("code", m.code());
    values.put("validity", validity(Duration.between(now, m.expiresAt())));
    if (m.linkToken() != null) values.put("link", publicUrl + m.linkPath());
    return switch (m.purpose()) {
      case ACTIVATION -> render("activation", "Activez votre compte", school, values);
      case INVITATION -> render("invitation", "Votre compte EduDrive vous attend", school, values);
      case PASSWORD_RESET ->
          render("password-reset", "Réinitialisation de votre mot de passe", school, values);
      case EMAIL_CHANGE, PHONE_CHANGE ->
          render("contact-change", "Confirmez votre nouvel email", school, values);
    };
  }

  Mail emailChanged(String firstName, SchoolSettings school) {
    return render(
        "email-changed", "Votre email a été modifié", school, Map.of("firstName", firstName));
  }

  Mail offHours(Login login, SchoolSettings school) {
    return render(
        "off-hours", "Connexion hors horaires", school,
        Map.of(
            "name", login.fullName(),
            "role",
                switch (login.role()) {
                  case ADMIN -> "administrateur";
                  case SECRETARY -> "secrétariat";
                  case INSTRUCTOR -> "moniteur";
                  case STUDENT -> "élève";
                },
            "when", WHEN.format(login.at())));
  }

  private static String validity(Duration left) {
    long minutes = Math.max(1, Math.round(left.toSeconds() / 60.0));
    if (minutes == 1) return "1 minute";
    if (minutes < 120) return minutes + " minutes";
    long hours = Math.round(minutes / 60.0);
    return hours < 48 ? hours + " heures" : Math.round(hours / 24.0) + " jours";
  }

  private Mail render(String template, String subject, SchoolSettings school, Map<String, Object> values) {
    var context = new Context(Locale.FRENCH, values);
    context.setVariable("school", school.name());
    context.setVariable("schoolAddress", school.address());
    context.setVariable("schoolPhone", school.phone());
    context.setVariable("subject", subject);
    return new Mail(subject + " - " + school.name(), html.process(template, context), text.process(template, context));
  }
}
