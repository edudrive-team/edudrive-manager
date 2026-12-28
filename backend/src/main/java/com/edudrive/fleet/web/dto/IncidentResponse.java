package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleIncidentEntity;
import java.time.Instant;
import java.util.UUID;

/** Données renvoyées pour un incident de véhicule. */
public record IncidentResponse(UUID id,UUID vehicleId,String description,Instant reportedAt,Instant resolvedAt,UUID reportedBy,UUID lessonReference,String severity,String status){
    public static IncidentResponse from(VehicleIncidentEntity i){return new IncidentResponse(i.getId(),i.getVehicleId(),i.getDescription(),i.getReportedAt(),i.getResolvedAt(),i.getReportedBy(),i.getLessonReference(),i.getSeverity(),i.getStatus());}
}
