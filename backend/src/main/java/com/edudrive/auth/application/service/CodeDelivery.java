package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.auth.domain.port.CodeSender.CodeMessage;
import com.edudrive.security.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Transmet le code après le commit : jamais de message pour une inscription annulée. */
@Component
public class CodeDelivery {
  private static final Logger LOG = LoggerFactory.getLogger(CodeDelivery.class);

  private final ObjectProvider<CodeSender> senders;

  public CodeDelivery(ObjectProvider<CodeSender> senders) {
    this.senders = senders;
  }

  /** Même principe que M2 : fournisseur absent = erreur explicite, pas un succès apparent. */
  void requireAvailable() {
    if (senders.getIfAvailable() == null)
      throw new ApiException(
          ApiException.Kind.UNAVAILABLE,
          "CODE_DELIVERY_UNAVAILABLE",
          "L'envoi des codes n'est pas configuré.");
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void deliver(CodeMessage message) {
    try {
      senders.getObject().send(message);
    } catch (RuntimeException error) {
      // Type seul : le message d'un fournisseur externe pourrait contenir le code.
      LOG.error("Échec de l'envoi d'un code {} : {}", message.purpose(), error.getClass().getName());
    }
  }
}
