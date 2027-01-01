package com.edudrive.administration.infrastructure.integration;

import com.edudrive.administration.domain.model.ReminderCase.Channel;
import com.edudrive.administration.domain.port.ReminderNotifier;
import com.edudrive.notifications.application.service.NotificationDispatcher;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Passe par le service de notifications de M4, dans la même transaction que le suivi de M1.
 *
 * <p>LIMITE CONNUE : {@code enqueue} ne permet pas de choisir le canal, M4 envoie donc chaque
 * relance sur tous les canaux autorisés par l'élève. Le canal voulu est gardé dans
 * student_reminders ; il suffira de le transmettre ici quand M4 l'acceptera.
 */
@Component
public class NotificationReminderNotifier implements ReminderNotifier {
  private final NotificationDispatcher notifications;

  public NotificationReminderNotifier(NotificationDispatcher notifications) {
    this.notifications = notifications;
  }

  @Override
  public void send(
      UUID studentId, Channel channel, String eventType, String title, String body, String idempotencyKey) {
    notifications.enqueue(studentId, eventType, title, body, idempotencyKey);
  }
}
