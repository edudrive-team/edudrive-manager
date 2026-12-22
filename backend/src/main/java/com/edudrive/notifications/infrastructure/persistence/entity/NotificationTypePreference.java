package com.edudrive.notifications.infrastructure.persistence.entity;

import com.edudrive.notifications.domain.model.NotificationChannel;
import jakarta.persistence.*;
import java.util.UUID;

/** Mémorise une préférence de livraison pour un type d'événement et un canal. */
@Entity
@Table(name="notification_type_preference", uniqueConstraints =
    @UniqueConstraint(columnNames={"user_id","event_type","channel"}))
public class NotificationTypePreference {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id", nullable=false) private UUID userId;
    @Column(name="event_type", nullable=false, length=80) private String eventType;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=16) private NotificationChannel channel;
    @Column(nullable=false) private boolean enabled;
    protected NotificationTypePreference() {}
    public NotificationTypePreference(UUID user, String type, NotificationChannel channel, boolean enabled) {
        this.userId=user; this.eventType=type; this.channel=channel; this.enabled=enabled;
    }
    public UUID getUserId(){return userId;}
    public String getEventType(){return eventType;}
    public NotificationChannel getChannel(){return channel;}
    public boolean isEnabled(){return enabled;}
    public void setEnabled(boolean enabled){this.enabled=enabled;}
}
