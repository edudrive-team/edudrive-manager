package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.auth.domain.port.EmailChangeNotice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Démo et Postman uniquement : écrit le code en clair dans les logs. Absent par défaut ; choisi par
 * edudrive.security.code.delivery=log. Avec delivery=smtp, il ne sert qu'aux codes par téléphone.
 */
@Component
@ConditionalOnProperty(name = "edudrive.security.code.delivery", havingValue = "log")
public class LogCodeSender implements CodeSender, EmailChangeNotice {
  private static final Logger LOG = LoggerFactory.getLogger(LogCodeSender.class);

  public LogCodeSender() {
    LOG.warn("Codes écrits dans les logs (téléphone simulé) : réservé à la démo, jamais en production.");
  }

  @Override
  public void send(CodeMessage m) {
    if (m.code() != null)
      LOG.info("[DEMO] Code {} pour {} : {}", m.purpose(), m.destination(), m.code());
    if (m.linkToken() != null)
      LOG.info("[DEMO] Lien {} pour {} : {}", m.purpose(), m.destination(), m.linkPath());
  }

  @Override
  public void emailChanged(Change c) {
    LOG.info("[DEMO] Message à {} : votre email a été modifié", c.oldEmail());
  }
}
