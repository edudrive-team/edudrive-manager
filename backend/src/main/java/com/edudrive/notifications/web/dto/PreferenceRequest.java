package com.edudrive.notifications.web.dto;

import com.edudrive.notifications.domain.model.NotificationChannel;
import jakarta.validation.constraints.NotNull;

/**
 * Validated request data accepted by the notifications module's API.
 */
public record PreferenceRequest(@NotNull NotificationChannel channel,boolean enabled){}
