package com.edudrive.notifications.web.dto;

import com.edudrive.notifications.domain.model.NotificationChannel;
import jakarta.validation.constraints.NotNull;

public record PreferenceRequest(@NotNull NotificationChannel channel,boolean enabled){}
