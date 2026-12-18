package com.edudrive.communication.web.dto;
import com.edudrive.communication.infrastructure.persistence.entity.AlertEntity;import java.time.Instant;import java.util.UUID;
/**
 * Response data returned by the communication module's API.
 */
public record AlertResponse(UUID id,UUID creatorId,String alertType,UUID lessonReference,String details,String status,Instant createdAt,Instant resolvedAt){
    public static AlertResponse from(AlertEntity a){return new AlertResponse(a.getId(),a.getCreatorId(),a.getAlertType(),a.getLessonReference(),a.getDetails(),a.getStatus(),a.getCreatedAt(),a.getResolvedAt());}
}
