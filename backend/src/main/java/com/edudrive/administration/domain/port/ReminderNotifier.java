package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.ReminderCase.Channel;
import java.util.UUID;

/** Besoin de M1 : prévenir un élève sur UN canal. Rejouable sans doublon grâce à idempotencyKey. */
public interface ReminderNotifier {
  void send(
      UUID studentId, Channel channel, String eventType, String title, String body, String idempotencyKey);
}
