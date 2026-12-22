package com.edudrive.fleet.application.service;

import com.edudrive.fleet.domain.model.ReadingSource;
import com.edudrive.fleet.domain.port.FleetReadings;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleReadingJpaRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enregistre les relevés transmis par M3 et reconnaît le rejeu d'un relevé de séance. */
@Service
public class LessonFleetReadings implements FleetReadings {
    private final FleetService fleet;
    private final VehicleReadingJpaRepository readings;
    public LessonFleetReadings(FleetService fleet, VehicleReadingJpaRepository readings) {
        this.fleet = fleet; this.readings = readings;
    }
    /** Réutilise le relevé d'une séance déjà enregistrée si les valeurs sont identiques. */
    @Transactional
    public void recordLesson(UUID vehicle, UUID lesson, Instant at, int odometerKm, BigDecimal fuelLiters) {
        if (lesson == null || at == null || fuelLiters == null) throw new IllegalArgumentException("Relevé incomplet.");
        var existing = readings.findByLessonReference(lesson);
        if (existing.isPresent()) {
            var r = existing.get();
            if (!r.getVehicleId().equals(vehicle) || !r.getRecordedAt().equals(at) ||
                    r.getOdometerKm() != odometerKm || r.getFuelLiters().compareTo(fuelLiters) != 0)
                throw new IllegalArgumentException("Un autre relevé existe pour cette séance.");
            return;
        }
        var reading = fleet.recordReading(vehicle, at, odometerKm, fuelLiters, ReadingSource.LESSON, null);
        reading.attachLesson(lesson);
    }
}
