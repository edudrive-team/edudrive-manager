package com.edudrive.communication.web.dto;
import com.edudrive.communication.infrastructure.persistence.entity.FeedbackEntity;import java.time.Instant;import java.util.UUID;
/** Données renvoyées pour un retour avec note et commentaire. */
public record FeedbackResponse(UUID id,UUID authorId,UUID targetId,UUID lessonReference,int rating,String comment,Instant createdAt){
    public static FeedbackResponse from(FeedbackEntity f){return new FeedbackResponse(f.getId(),f.getAuthorId(),f.getTargetId(),f.getLessonReference(),f.getRating(),f.getComment(),f.getCreatedAt());}
}
