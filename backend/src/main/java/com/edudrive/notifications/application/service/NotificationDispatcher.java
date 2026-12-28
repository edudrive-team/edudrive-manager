package com.edudrive.notifications.application.service;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationTypePreferences;
import com.edudrive.notifications.infrastructure.persistence.entity.DeliveryAttemptEntity;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationPreferenceEntity;
import com.edudrive.notifications.infrastructure.persistence.repository.DeliveryAttemptJpaRepository;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationJpaRepository;
import com.edudrive.notifications.infrastructure.persistence.repository.NotificationPreferenceJpaRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Prépare les livraisons selon les préférences puis traite les tentatives en attente. */
@Service
public class NotificationDispatcher {
    private final NotificationJpaRepository notifications;
    private final DeliveryAttemptJpaRepository attempts;
    private final NotificationPreferenceJpaRepository preferences;
    private final List<NotificationChannelProvider> providers;
    private final NotificationTypePreferences typePreferences;

    public NotificationDispatcher(NotificationJpaRepository notifications,DeliveryAttemptJpaRepository attempts,
                                  NotificationPreferenceJpaRepository preferences,List<NotificationChannelProvider> providers, NotificationTypePreferences typePreferences){this.notifications=notifications;this.attempts=attempts;this.preferences=preferences;this.providers=providers;this.typePreferences=typePreferences;}

    /** Crée la notification et les tentatives autorisées par les préférences du destinataire. */
    @Transactional
    public NotificationEntity enqueue(UUID recipient,String eventType,String title,String body,String idempotencyKey){
        if(recipient==null) throw new IllegalArgumentException("Le destinataire est obligatoire");
        if(idempotencyKey==null||idempotencyKey.isBlank()||idempotencyKey.length()>160)throw new IllegalArgumentException("Clé d'idempotence obligatoire (160 caractères maximum)");
        NotificationEntity notification=notifications.findByIdempotencyKey(idempotencyKey).orElseGet(()->notifications.save(new NotificationEntity(recipient,eventType,title,body,idempotencyKey)));
        if(!notification.getRecipientId().equals(recipient)) throw new IllegalArgumentException("La clé d'idempotence appartient à un autre destinataire");
        // Une tentative est créée pour chaque canal autorisé par les préférences.
        for(NotificationChannel channel:NotificationChannel.values()){
            boolean enabled=preferences.findByUserIdAndChannel(recipient,channel).map(NotificationPreferenceEntity::isEnabled).orElse(true);
            enabled = enabled && typePreferences.findByUserIdAndEventTypeAndChannel(recipient,eventType,channel)
                .map(p -> p.isEnabled()).orElse(true);
            if(enabled && !attempts.existsByNotification_IdAndChannel(notification.getId(),channel)){
                attempts.save(new DeliveryAttemptEntity(notification,channel));
            }
        }
        return notification;
    }

    /** Livre les tentatives arrivées à échéance et espace les reprises après un échec. */
    @Scheduled(fixedDelayString="${edudrive.notifications.dispatch-delay-ms:5000}")
    @Transactional
    public void dispatchDue(){
        List<DeliveryAttemptEntity> due=attempts.findDue(Instant.now());
        for(DeliveryAttemptEntity attempt:due){
            try{
                NotificationChannelProvider provider=providers.stream().filter(p->p.channel()==attempt.getChannel()).findFirst()
                        .orElseThrow(()->new IllegalStateException("Aucun fournisseur configuré pour "+attempt.getChannel()));
                provider.deliver(attempt.getNotification());
                attempt.delivered(Instant.now());
            }catch(Exception error){
                // Le délai augmente après chaque échec, dans la limite d'une heure.
                int next=attempt.getAttemptCount()+1;
                long delay=Math.min(3600L,30L*(1L<<Math.min(next,7)));
                attempt.failed(error.getMessage()==null?"Delivery failed":error.getMessage(),Instant.now().plusSeconds(delay));
            }
        }
    }
}
