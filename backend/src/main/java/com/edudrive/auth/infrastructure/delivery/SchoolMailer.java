package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.auth.infrastructure.delivery.MailTemplates.Mail;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;

/**
 * Envoi SMTP en arrière-plan. Le client n'attend pas le serveur de mails, et la durée de la réponse
 * ne révèle pas si un compte existe.
 *
 * <p>Rien n'est gardé : un email perdu se redemande (nouveau code). Les erreurs sont journalisées
 * par leur type seul, jamais avec le contenu du message.
 */
class SchoolMailer implements DisposableBean {
  private static final Logger log = LoggerFactory.getLogger(SchoolMailer.class);
  private static final int MAX_WAITING = 500;

  private final JavaMailSender smtp;
  private final SchoolSettingsService settings;
  private final String from;

  // Privé et non un bean : un bean Executor remplacerait celui de Spring Boot pour toute l'API.
  private final ThreadPoolExecutor worker =
      new ThreadPoolExecutor(
          2, 2, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>(MAX_WAITING),
          task -> new Thread(task, "m1-mail"));

  SchoolMailer(JavaMailSender smtp, SchoolSettingsService settings, String from) {
    this.smtp = smtp;
    this.settings = settings;
    this.from = from;
  }

  /** Exécute work en arrière-plan. */
  void later(String what, Runnable work) {
    try {
      worker.execute(
          () -> {
            try {
              work.run();
            } catch (Exception e) {
              log.error("Email {} non envoyé : {}", what, e.getClass().getName());
            }
          });
    } catch (RejectedExecutionException full) {
      log.error("Email {} abandonné : trop d'emails en attente", what);
    }
  }

  void send(String to, Function<SchoolSettings, Mail> content) {
    var school = settings.current();
    Mail mail = content.apply(school);
    smtp.send(
        mime -> {
          var message = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
          message.setFrom(from, school.name());
          message.setTo(to);
          message.setSubject(mail.subject().replaceAll("\\R", " "));
          message.setText(mail.text(), mail.html());
        });
  }

  @Override
  public void destroy() throws InterruptedException {
    worker.shutdown();
    worker.awaitTermination(10, TimeUnit.SECONDS);
  }
}
