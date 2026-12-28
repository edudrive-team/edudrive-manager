package com.edudrive.fleet.application.service;

import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Calcule les motifs qui empêchent l'affectation d'un véhicule à une date donnée. */
@Component
public class MaintenancePolicy {
    /** Accumule les motifs liés à l'état, aux documents, à l'entretien et aux incidents. */
    public List<String> eligibilityReasons(VehicleEntity vehicle, LocalDate onDate, boolean hasOpenIncident, boolean hasOpenRepair, boolean explicitMaintenanceDue) {
        List<String> reasons = new ArrayList<>();
        if (vehicle.getStatus() != VehicleStatus.AVAILABLE) reasons.add("Véhicule indisponible : " + vehicle.getStatus());
        if (vehicle.getInsuranceValidUntil().isBefore(onDate)) reasons.add("Assurance expirée");
        if (vehicle.getInsuranceValidFrom().isAfter(onDate)) reasons.add("Assurance pas encore valide");
        if (!vehicle.isInspectionPassed()) reasons.add("Contrôle technique non validé");
        if (vehicle.getInspectionValidUntil().isBefore(onDate)) reasons.add("Contrôle technique expiré");
        if (vehicle.getOdometerKm() >= vehicle.getNextMaintenanceAtKm() || explicitMaintenanceDue) reasons.add("Entretien dû");
        if (hasOpenIncident) reasons.add("Incident non résolu");
        if (hasOpenRepair) reasons.add("Réparation en cours");
        return List.copyOf(reasons);
    }
}
