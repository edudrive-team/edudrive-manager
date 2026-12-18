package com.edudrive.notifications.web.dto;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationPreferenceEntity;
import java.util.UUID;

/**
 * Response data returned by the notifications module's API.
 */
public record PreferenceResponse(UUID userId,NotificationChannel channel,boolean enabled){
    public static PreferenceResponse from(NotificationPreferenceEntity p){return new PreferenceResponse(p.getUserId(),p.getChannel(),p.isEnabled());}
}
