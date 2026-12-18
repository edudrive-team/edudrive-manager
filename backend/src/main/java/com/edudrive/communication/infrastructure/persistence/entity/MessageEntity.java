package com.edudrive.communication.infrastructure.persistence.entity;

import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;

/**
 * JPA persistence model for the communication module. Its fields map to stored database data.
 */
@Entity @Table(name="communication_message",uniqueConstraints=@UniqueConstraint(name="uk_message_idempotency",columnNames="idempotency_key"))
public class MessageEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="sender_id",nullable=false) private UUID senderId;
    @Column(name="recipient_id",nullable=false) private UUID recipientId;
    @Column(name="context_type",nullable=false,length=20) private String contextType;
    @Column(name="context_id",nullable=false) private UUID contextId;
    @Column(nullable=false,length=3000) private String body;
    @Column(name="created_at",nullable=false) private Instant createdAt=Instant.now();
    @Column(name="read_at") private Instant readAt;
    @Column(name="idempotency_key",nullable=false,length=160) private String idempotencyKey;
    protected MessageEntity(){}
    public MessageEntity(UUID senderId,UUID recipientId,String contextType,UUID contextId,String body,String key){
        this.senderId=senderId;this.recipientId=recipientId;this.contextType=contextType;this.contextId=contextId;this.body=body;this.idempotencyKey=key;
    }
    public UUID getId(){return id;}public UUID getSenderId(){return senderId;}public UUID getRecipientId(){return recipientId;}
    public String getContextType(){return contextType;}public UUID getContextId(){return contextId;}public String getBody(){return body;}
    public Instant getCreatedAt(){return createdAt;}public Instant getReadAt(){return readAt;}public String getIdempotencyKey(){return idempotencyKey;}
    public void markRead(){if(readAt==null)readAt=Instant.now();}
}
