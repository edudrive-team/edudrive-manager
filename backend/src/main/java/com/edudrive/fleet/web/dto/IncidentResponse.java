package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleIncidentEntity;
import java.time.Instant;
import java.util.UUID;

/**
 * Response data returned by the fleet module's API.
 */
public record IncidentResponse(UUID id,UUID vehicleId,String description,Instant reportedAt,Instant resolvedAt,UUID reportedBy,UUID lessonReference){
    public static IncidentResponse from(VehicleIncidentEntity i){return new IncidentResponse(i.getId(),i.getVehicleId(),i.getDescription(),i.getReportedAt(),i.getResolvedAt(),i.getReportedBy(),i.getLessonReference());}
}
