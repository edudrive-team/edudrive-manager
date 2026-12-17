package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.auth.domain.port.CodeSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Démo et Postman uniquement : écrit le code en clair dans les logs. Absent par défaut ; activé par
 * edudrive.security.code.log-delivery=true, il passe alors devant l'envoi réel de M4.
 */
@Component
@Primary
@ConditionalOnProperty(name = "edudrive.security.code.log-delivery", havingValue = "true")
public class LogCodeSender implements CodeSender {
  private static final Logger LOG = LoggerFactory.getLogger(LogCodeSender.class);

  public LogCodeSender() {
    LOG.warn("Envoi des codes dans les logs ACTIVÉ : réservé à la démo, jamais en production.");
  }

  @Override
  public void send(CodeMessage m) {
    LOG.info("[DEMO] Code {} pour {} : {}", m.purpose(), m.destination(), m.code());
  }
}
