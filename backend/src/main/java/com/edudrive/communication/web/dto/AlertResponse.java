package com.edudrive.communication.web.dto;
import com.edudrive.communication.infrastructure.persistence.entity.AlertEntity;import java.time.Instant;import java.util.UUID;
/** Données renvoyées pour une alerte de communication. */
public record AlertResponse(UUID id,UUID creatorId,String alertType,UUID lessonReference,String details,String status,Instant createdAt,Instant resolvedAt,Double latitude,Double longitude){
    public static AlertResponse from(AlertEntity a){return new AlertResponse(a.getId(),a.getCreatorId(),a.getAlertType(),a.getLessonReference(),a.getDetails(),a.getStatus(),a.getCreatedAt(),a.getResolvedAt(),a.getLatitude(),a.getLongitude());}
}
