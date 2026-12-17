package com.edudrive.booking.domain.port;

import java.time.OffsetDateTime;
import java.util.UUID;

/** M4 vérifie l'état, les échéances et la catégorie ; M2 garde l'occupation horaire. */
public interface FleetEligibility {
  void requireEligible(
      UUID vehicle, String licenseCategory, OffsetDateTime start, OffsetDateTime end);
}
