package com.edudrive.communication.web.dto;
import com.edudrive.communication.infrastructure.persistence.entity.MessageEntity;import java.time.Instant;import java.util.UUID;
/**
 * Response data returned by the communication module's API.
 */
public record MessageResponse(UUID id,UUID senderId,UUID recipientId,String contextType,UUID contextId,String body,Instant createdAt,Instant readAt){
    public static MessageResponse from(MessageEntity m){return new MessageResponse(m.getId(),m.getSenderId(),m.getRecipientId(),m.getContextType(),m.getContextId(),m.getBody(),m.getCreatedAt(),m.getReadAt());}
}
