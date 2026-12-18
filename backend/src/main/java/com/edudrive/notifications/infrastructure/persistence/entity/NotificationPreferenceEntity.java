package com.edudrive.notifications.infrastructure.persistence.entity;

import com.edudrive.notifications.domain.model.NotificationChannel;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
@Entity @Table(name="notification_preference",uniqueConstraints=@UniqueConstraint(name="uk_notification_preference",columnNames={"user_id","channel"}))
/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
public class NotificationPreferenceEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=16) private NotificationChannel channel;
    @Column(nullable=false) private boolean enabled=true;
    @Column(name="updated_at",nullable=false) private Instant updatedAt=Instant.now();
    protected NotificationPreferenceEntity(){}
    public NotificationPreferenceEntity(UUID userId,NotificationChannel channel,boolean enabled){this.userId=userId;this.channel=channel;this.enabled=enabled;}
    public UUID getId(){return id;} public UUID getUserId(){return userId;} public NotificationChannel getChannel(){return channel;}
    public boolean isEnabled(){return enabled;} public void setEnabled(boolean value){enabled=value;updatedAt=Instant.now();}
}
