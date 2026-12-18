package com.edudrive.notifications.infrastructure.persistence.entity;

import com.edudrive.notifications.domain.model.NotificationChannel;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
@Entity @Table(name="notification_delivery_attempt", uniqueConstraints=@UniqueConstraint(name="uk_delivery_notification_channel",columnNames={"notification_id","channel"}))
/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
public class DeliveryAttemptEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="notification_id") private NotificationEntity notification;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=16) private NotificationChannel channel;
    @Column(nullable=false,length=16) private String status="PENDING";
    @Column(name="attempt_count",nullable=false) private int attemptCount;
    @Column(name="next_attempt_at",nullable=false) private Instant nextAttemptAt=Instant.now();
    @Column(name="last_error",length=1000) private String lastError;
    @Column(name="delivered_at") private Instant deliveredAt;
    protected DeliveryAttemptEntity(){}
    public DeliveryAttemptEntity(NotificationEntity notification,NotificationChannel channel){this.notification=notification;this.channel=channel;}
    public UUID getId(){return id;} public NotificationEntity getNotification(){return notification;} public NotificationChannel getChannel(){return channel;}
    public int getAttemptCount(){return attemptCount;} public Instant getNextAttemptAt(){return nextAttemptAt;}
    public boolean isPending(){return "PENDING".equals(status);}
    public void delivered(Instant at){status="DELIVERED";deliveredAt=at;lastError=null;}
    public void failed(String error,Instant retryAt){attemptCount++;lastError=error;nextAttemptAt=retryAt;if(attemptCount>=8)status="FAILED";}
}
