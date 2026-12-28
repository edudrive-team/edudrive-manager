package com.edudrive.notifications.web.dto;

import com.edudrive.notifications.domain.model.NotificationChannel;
import jakarta.validation.constraints.NotNull;

/** Données reçues pour une préférence de notification. */
public record PreferenceRequest(@NotNull NotificationChannel channel,boolean enabled){}
