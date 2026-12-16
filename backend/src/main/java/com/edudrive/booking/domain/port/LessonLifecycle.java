package com.edudrive.booking.domain.port;

import com.edudrive.booking.domain.model.Lesson;
import java.util.UUID;

/** Contrat public M3 ; la même version et la même clé doivent être conservées lors d'un rejeu. */
public interface LessonLifecycle {
  Lesson find(UUID actor, UUID lesson);

  Lesson start(UUID actor, UUID command, UUID lesson, long expectedVersion);

  Lesson complete(
      UUID actor, UUID command, UUID lesson, long expectedVersion, boolean authorizedOverdraft);
}
