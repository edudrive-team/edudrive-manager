package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.auth.domain.port.CodeSender;
import java.time.Clock;

/** Codes envoyés par email. Le téléphone reste simulé : le code est écrit dans les logs. */
class SmtpCodeSender implements CodeSender {
  private final SchoolMailer mailer;
  private final MailTemplates templates;
  private final CodeSender phone;
  private final Clock clock;

  SmtpCodeSender(SchoolMailer mailer, MailTemplates templates, CodeSender phone, Clock clock) {
    this.mailer = mailer;
    this.templates = templates;
    this.phone = phone;
    this.clock = clock;
  }

  @Override
  public void send(CodeMessage m) {
    if (m.channel() == Channel.SMS) {
      phone.send(m);
      return;
    }
    mailer.later(
        m.purpose().name(),
        () -> {
          var now = clock.instant();
          if (now.isAfter(m.expiresAt())) return; // code périmé pendant l'attente : inutile
          mailer.send(m.destination(), school -> templates.code(m, school, now));
        });
  }
}
