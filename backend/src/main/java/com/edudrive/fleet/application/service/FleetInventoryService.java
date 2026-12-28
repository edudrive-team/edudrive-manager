package com.edudrive.fleet.application.service;

import com.edudrive.fleet.domain.port.FleetInventory;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleJpaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fournit une vue des véhicules aux autres modules sans exposer les entités de persistance. */
@Service
public class FleetInventoryService implements FleetInventory {
    private final VehicleJpaRepository vehicles;
    public FleetInventoryService(VehicleJpaRepository vehicles) { this.vehicles = vehicles; }
    @Transactional(readOnly = true)
    public List<Vehicle> snapshot() {
        return vehicles.findAll().stream().map(v -> new Vehicle(v.getId(), v.getRegistration(),
            v.getMake(), v.getModel(), v.getOdometerKm(), v.getNextMaintenanceAtKm(), v.getStatus(),
            v.getInsuranceValidFrom(), v.getInsuranceValidUntil(), v.getInspectionValidUntil())).toList();
    }
}
