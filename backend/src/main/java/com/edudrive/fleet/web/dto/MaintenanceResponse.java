package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.infrastructure.persistence.entity.MaintenanceEntity;import java.time.Instant;import java.time.LocalDate;import java.util.UUID;
/** Données renvoyées pour un entretien de véhicule. */
public record MaintenanceResponse(UUID id,LocalDate dueDate,Integer dueOdometerKm,String description,Instant completedAt){
    public static MaintenanceResponse from(MaintenanceEntity m){return new MaintenanceResponse(m.getId(),m.getDueDate(),m.getDueOdometerKm(),m.getDescription(),m.getCompletedAt());}
}
