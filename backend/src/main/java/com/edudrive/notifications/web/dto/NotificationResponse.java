package com.edudrive.notifications.web.dto;

import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import java.time.Instant;
import java.util.UUID;

/** Données renvoyées pour une notification. */
public record NotificationResponse(UUID id,String eventType,String title,String body,Instant createdAt,Instant readAt){
    public static NotificationResponse from(NotificationEntity n){return new NotificationResponse(n.getId(),n.getEventType(),n.getTitle(),n.getBody(),n.getCreatedAt(),n.getReadAt());}
}
