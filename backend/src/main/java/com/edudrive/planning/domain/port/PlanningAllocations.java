package com.edudrive.planning.domain.port;

import com.edudrive.planning.domain.model.AdvancedPlanning.Reservation;
import java.time.OffsetDateTime;
import java.util.*;

/** Source commune des occupations des leçons et des examens pratiques. */
public interface PlanningAllocations {
  boolean busy(
      String kind, UUID resource, OffsetDateTime start, OffsetDateTime end, UUID excludedOwner);

  List<Reservation> instructorReservations(
      UUID instructor, OffsetDateTime start, OffsetDateTime end);
}
