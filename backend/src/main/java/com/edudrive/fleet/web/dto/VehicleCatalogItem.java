package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import java.util.UUID;

/** Informations minimales nécessaires au choix d'un véhicule pour une réservation. */
public record VehicleCatalogItem(UUID id, String make, String model, String licenseCategory, String gearbox) {
    public static VehicleCatalogItem from(VehicleEntity v) {
        return new VehicleCatalogItem(v.getId(), v.getMake(), v.getModel(), v.getLicenseCategory(), v.getGearbox());
    }
}
