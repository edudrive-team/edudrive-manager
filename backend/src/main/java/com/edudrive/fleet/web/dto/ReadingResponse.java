package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.domain.model.ReadingSource;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleReadingEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Données renvoyées pour un relevé de kilométrage et de carburant. */
public record ReadingResponse(UUID id,UUID vehicleId,Instant recordedAt,int odometerKm,BigDecimal fuelLiters,ReadingSource source,String note){
    public static ReadingResponse from(VehicleReadingEntity r){return new ReadingResponse(r.getId(),r.getVehicleId(),r.getRecordedAt(),r.getOdometerKm(),r.getFuelLiters(),r.getSource(),r.getNote());}
}
