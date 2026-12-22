package com.edudrive.fleet.application.service;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.FleetEligibility;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleJpaRepository;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contrat M2. Les conflits horaires restent gérés par la planification. */
@Service
public class BookingFleetEligibility implements FleetEligibility {
    private final FleetService fleet;
    private final VehicleJpaRepository vehicles;
    public BookingFleetEligibility(FleetService fleet, VehicleJpaRepository vehicles) {
        this.fleet = fleet;
        this.vehicles = vehicles;
    }
    /** Compare la catégorie et les échéances demandées à l'état de la flotte pour M2. */
    @Override
    @Transactional(readOnly = true)
    public void requireEligible(UUID id, String category, OffsetDateTime start, OffsetDateTime end) {
        if (id == null || category == null || start == null || end == null || !end.isAfter(start))
            throw BookingException.invalid("Affectation de véhicule incomplète.");
        var vehicle = vehicles.findById(id).orElseThrow(() -> BookingException.missing("Véhicule"));
        if (!vehicle.getLicenseCategory().equalsIgnoreCase(category.trim()))
            throw BookingException.conflict("VEHICLE_CATEGORY", "Catégorie de véhicule incompatible.");
        for (var date : java.util.Set.copyOf(java.util.List.of(start.toLocalDate(), end.toLocalDate()))) {
            var reasons = fleet.eligibility(id, date);
            if (!reasons.isEmpty())
                throw BookingException.conflict("VEHICLE_UNAVAILABLE", String.join(" ; ", reasons));
        }
    }
}
