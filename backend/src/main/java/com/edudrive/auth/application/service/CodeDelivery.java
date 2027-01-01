package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.auth.domain.port.CodeSender.CodeMessage;
import com.edudrive.auth.domain.port.EmailChangeNotice;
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
  private final ObjectProvider<EmailChangeNotice> notices;

  public CodeDelivery(
      ObjectProvider<CodeSender> senders, ObjectProvider<EmailChangeNotice> notices) {
    this.senders = senders;
    this.notices = notices;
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

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void deliver(EmailChangeNotice.Change change) {
    try {
      notices.ifAvailable(n -> n.emailChanged(change));
    } catch (RuntimeException error) {
      LOG.error("Ancien email non prévenu du changement : {}", error.getClass().getName());
    }
  }
}
