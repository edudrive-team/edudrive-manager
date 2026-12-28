package com.edudrive.notifications.application.service;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;

/** Contrat commun aux adaptateurs de livraison des notifications. */
public interface NotificationChannelProvider {
    NotificationChannel channel();
    void deliver(NotificationEntity notification) throws Exception;
}
