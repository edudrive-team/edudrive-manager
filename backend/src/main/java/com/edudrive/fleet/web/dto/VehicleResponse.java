package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.domain.model.FuelType;
import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Response data returned by the fleet module's API.
 */
public record VehicleResponse(UUID id, String registration, String make, String model, int year,
                              FuelType fuelType, int odometerKm, int nextMaintenanceAtKm,
                              VehicleStatus status, LocalDate insuranceValidFrom, LocalDate insuranceValidUntil, LocalDate inspectionValidUntil) {
    public static VehicleResponse from(VehicleEntity v) {
        return new VehicleResponse(v.getId(), v.getRegistration(), v.getMake(), v.getModel(), v.getYear(),
                v.getFuelType(), v.getOdometerKm(), v.getNextMaintenanceAtKm(), v.getStatus(),
                v.getInsuranceValidFrom(), v.getInsuranceValidUntil(), v.getInspectionValidUntil());
    }
}
