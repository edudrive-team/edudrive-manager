package com.edudrive.fleet.domain.port;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Relevé de fin de séance fourni par M3. Une séance identifie un relevé. */
public interface FleetReadings {
    void recordLesson(UUID vehicle, UUID lesson, Instant at, int odometerKm, BigDecimal fuelLiters);
}
