package com.edudrive.booking.domain.port;

import com.edudrive.booking.domain.model.*;
import java.time.OffsetDateTime;
import java.util.*;

/** Reçus des commandes et faits durables ; l'envoi des notifications reste chez M4. */
public interface BookingJournal {
  record Receipt(UUID actor, String fingerprint, UUID lessonId) {}

  record Event(
      UUID id,
      UUID lessonId,
      String type,
      LessonStatus status,
      long version,
      OffsetDateTime occurredAt) {}

  Optional<Receipt> findCommand(UUID command);

  void recordCommand(UUID command, UUID actor, String fingerprint, UUID lesson);

  void recordEvent(Lesson lesson, String type, OffsetDateTime occurredAt);

  void recordVehicleUnavailability(UUID sourceEventId, Lesson lesson, OffsetDateTime occurredAt);
}
