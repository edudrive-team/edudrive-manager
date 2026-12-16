package com.edudrive.booking.domain.port;

import com.edudrive.booking.domain.model.Lesson;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Appel interne de M4 après changement d'état du véhicule ; aucune affectation n'est supprimée
 * implicitement.
 */
public interface VehicleUnavailabilityListener {
  List<Lesson> vehicleUnavailable(
      UUID eventId, UUID vehicleId, OffsetDateTime start, OffsetDateTime end);
}
