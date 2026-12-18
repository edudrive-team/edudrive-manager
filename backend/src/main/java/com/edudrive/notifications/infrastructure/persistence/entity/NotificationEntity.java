package com.edudrive.notifications.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
@Entity @Table(name="notification", uniqueConstraints=@UniqueConstraint(name="uk_notification_idempotency", columnNames="idempotency_key"))
public class NotificationEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="recipient_id", nullable=false) private UUID recipientId;
    @Column(name="event_type", nullable=false, length=80) private String eventType;
    @Column(nullable=false, length=160) private String title;
    @Column(nullable=false, length=2000) private String body;
    @Column(name="created_at", nullable=false) private Instant createdAt=Instant.now();
    @Column(name="read_at") private Instant readAt;
    @Column(name="idempotency_key", nullable=false, length=160) private String idempotencyKey;
    protected NotificationEntity() {}
    public NotificationEntity(UUID recipientId,String type,String title,String body,String key){this.recipientId=recipientId;this.eventType=type;this.title=title;this.body=body;this.idempotencyKey=key;}
    public UUID getId(){return id;} public UUID getRecipientId(){return recipientId;} public String getEventType(){return eventType;}
    public String getTitle(){return title;} public String getBody(){return body;} public Instant getCreatedAt(){return createdAt;}
    public Instant getReadAt(){return readAt;} public String getIdempotencyKey(){return idempotencyKey;}
    public void markRead(){if(readAt==null)readAt=Instant.now();}
}
