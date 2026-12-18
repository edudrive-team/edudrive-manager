package com.edudrive.notifications.web.dto;

import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import java.time.Instant;
import java.util.UUID;

/**
 * Response data returned by the notifications module's API.
 */
public record NotificationResponse(UUID id,String eventType,String title,String body,Instant createdAt,Instant readAt){
    public static NotificationResponse from(NotificationEntity n){return new NotificationResponse(n.getId(),n.getEventType(),n.getTitle(),n.getBody(),n.getCreatedAt(),n.getReadAt());}
}
