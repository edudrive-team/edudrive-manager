package com.edudrive.notifications.application.service;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationPreferenceEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationJpaRepository;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationPreferenceJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

/**
 * Application service for the notifications module. It coordinates the module's use cases and business rules.
 */
@Service
public class NotificationCenterService {
    private final NotificationJpaRepository notifications;
    private final NotificationPreferenceJpaRepository preferences;
    public NotificationCenterService(NotificationJpaRepository notifications,NotificationPreferenceJpaRepository preferences){this.notifications=notifications;this.preferences=preferences;}
    @Transactional(readOnly=true) public List<NotificationEntity> list(UUID userId){return notifications.findTop100ByRecipientIdOrderByCreatedAtDesc(userId);}
    @Transactional(readOnly=true) public List<NotificationPreferenceEntity> preferences(UUID userId){return preferences.findAllByUserId(userId);}
    @Transactional public NotificationEntity markRead(UUID userId,UUID notificationId){
        NotificationEntity n=notifications.findById(notificationId).orElseThrow(()->new IllegalArgumentException("Notification introuvable"));
        if(!n.getRecipientId().equals(userId))throw new IllegalArgumentException("Notification non autorisée");
        n.markRead();return n;
    }
    @Transactional public NotificationPreferenceEntity setPreference(UUID userId,NotificationChannel channel,boolean enabled){
        NotificationPreferenceEntity pref=preferences.findByUserIdAndChannel(userId,channel).orElseGet(()->new NotificationPreferenceEntity(userId,channel,enabled));
        pref.setEnabled(enabled);return preferences.save(pref);
    }
}
