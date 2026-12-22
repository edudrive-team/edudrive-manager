package com.edudrive.fleet.domain.port;

import com.edudrive.fleet.domain.model.VehicleStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Lecture publique de la flotte pour la supervision. */
public interface FleetInventory {
    record Vehicle(UUID id, String registration, String make, String model, int odometerKm,
                   int nextMaintenanceAtKm, VehicleStatus status, LocalDate insuranceFrom,
                   LocalDate insuranceUntil, LocalDate inspectionUntil) {}
    List<Vehicle> snapshot();
}
