package com.edudrive.booking.domain.port;

import java.util.*;

/** Contrat interne pour M4 : lire les faits puis acquitter après livraison réussie. */
public interface LessonEvents {
  List<BookingJournal.Event> pendingEvents(int limit);

  void acknowledge(UUID eventId);
}
