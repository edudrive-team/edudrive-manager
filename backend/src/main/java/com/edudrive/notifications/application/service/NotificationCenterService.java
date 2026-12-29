package com.edudrive.notifications.application.service;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationTypePreference;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationTypePreferences;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationPreferenceEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationJpaRepository;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationPreferenceJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

/** Gère l'historique des notifications, leur lecture et les préférences des destinataires. */
@Service
public class NotificationCenterService {
    private final NotificationJpaRepository notifications;
    private final NotificationPreferenceJpaRepository preferences;
    private final NotificationTypePreferences types;
    public NotificationCenterService(NotificationJpaRepository notifications, NotificationPreferenceJpaRepository preferences,
            NotificationTypePreferences types){this.notifications=notifications;this.preferences=preferences;this.types=types;}
    public record TypeSetting(String eventType, NotificationChannel channel, boolean enabled) {}
    @Transactional(readOnly=true)
    public List<TypeSetting> typeSettings(UUID user) {
        return types.findAllByUserId(user).stream().map(p -> new TypeSetting(p.getEventType(),p.getChannel(),p.isEnabled())).toList();
    }
    /** Enregistre la préférence d'un type d'événement pour un canal. */
    @Transactional
    public TypeSetting setType(UUID user, String type, NotificationChannel channel, boolean enabled) {
        var p=types.findByUserIdAndEventTypeAndChannel(user,type,channel)
            .orElseGet(() -> new NotificationTypePreference(user,type,channel,enabled));
        p.setEnabled(enabled); types.save(p);
        return new TypeSetting(type,channel,enabled);
    }
    @Transactional(readOnly=true) public List<NotificationEntity> list(UUID userId){return notifications.findTop100ByRecipientIdOrderByCreatedAtDesc(userId);}
    @Transactional(readOnly=true) public List<NotificationPreferenceEntity> preferences(UUID userId){return preferences.findAllByUserId(userId);}
    @Transactional public NotificationEntity markRead(UUID userId,UUID notificationId){
        NotificationEntity n=notifications.findByIdAndRecipientId(notificationId,userId)
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        n.markRead();return n;
    }
    @Transactional public NotificationPreferenceEntity setPreference(UUID userId,NotificationChannel channel,boolean enabled){
        NotificationPreferenceEntity pref=preferences.findByUserIdAndChannel(userId,channel).orElseGet(()->new NotificationPreferenceEntity(userId,channel,enabled));
        pref.setEnabled(enabled);return preferences.save(pref);
    }
}
