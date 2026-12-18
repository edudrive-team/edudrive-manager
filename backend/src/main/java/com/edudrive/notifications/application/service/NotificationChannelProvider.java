package com.edudrive.notifications.application.service;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;

/**
 * Infrastructure adapter that supplies a replaceable external capability for the notifications module.
 */
public interface NotificationChannelProvider {
    NotificationChannel channel();
    void deliver(NotificationEntity notification) throws Exception;
}
