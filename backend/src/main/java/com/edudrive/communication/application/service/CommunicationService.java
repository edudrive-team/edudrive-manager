package com.edudrive.communication.application.service;

import com.edudrive.communication.infrastructure.persistence.entity.*;
import com.edudrive.communication.infrastructure.persistence.repository.*;
import com.edudrive.communication.web.dto.*;
import com.edudrive.fleet.application.port.WeatherPort;
import com.edudrive.notifications.application.service.NotificationDispatcher;
import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import java.util.List;import java.util.UUID;

/**
 * Application service for the communication module. It coordinates the module's use cases and business rules.
 */
@Service
public class CommunicationService {
    private final MessageJpaRepository messages;private final FeedbackJpaRepository feedback;private final AlertJpaRepository alerts;
    private final NotificationDispatcher notifications;private final WeatherPort weather;
    public CommunicationService(MessageJpaRepository messages,FeedbackJpaRepository feedback,AlertJpaRepository alerts,
                                NotificationDispatcher notifications,WeatherPort weather){this.messages=messages;this.feedback=feedback;this.alerts=alerts;this.notifications=notifications;this.weather=weather;}

    /** Validates the conversation context, stores an idempotent message, and notifies its recipient. */
    @Transactional
    public MessageEntity sendMessage(String contextType,UUID contextId,MessageRequest request,String key){
        String type=contextType.toUpperCase(java.util.Locale.ROOT);
        if(!List.of("DOSSIER","LESSON").contains(type))throw new IllegalArgumentException("Contexte autorisé : DOSSIER ou LESSON");
        if(request.senderId().equals(request.recipientId()))throw new IllegalArgumentException("Un message doit avoir un autre destinataire");
        if(key==null||key.isBlank()||key.length()>152)throw new IllegalArgumentException("Clé d'idempotence requise (152 caractères maximum)");
        MessageEntity message=messages.findByIdempotencyKey(key).orElseGet(()->messages.save(new MessageEntity(request.senderId(),request.recipientId(),type,contextId,request.body().trim(),key)));
        if(!message.getContextType().equals(type)||!message.getContextId().equals(contextId)||!message.getSenderId().equals(request.senderId())||!message.getRecipientId().equals(request.recipientId()))throw new IllegalArgumentException("Clé d'idempotence réutilisée pour une autre conversation");
        notifications.enqueue(request.recipientId(),"MESSAGE","Nouveau message",request.body().trim(),"message:"+key);
        return message;
    }

    /** Loads recent context messages and returns only the messages visible to the requested participant. */
    @Transactional(readOnly=true)
    public List<MessageEntity> conversation(String contextType,UUID contextId,UUID userId){
        String type=contextType.toUpperCase(java.util.Locale.ROOT);
        if(!List.of("DOSSIER","LESSON").contains(type))throw new IllegalArgumentException("Contexte autorisé : DOSSIER ou LESSON");
        List<MessageEntity> all=messages.findTop200ByContextTypeAndContextIdOrderByCreatedAtAsc(type,contextId);
        List<MessageEntity> visible=all.stream().filter(m->m.getSenderId().equals(userId)||m.getRecipientId().equals(userId)).toList();
        if(visible.isEmpty()&&!all.isEmpty())throw new IllegalArgumentException("Conversation non autorisée");
        return visible;
    }

    @Transactional public MessageEntity markRead(UUID messageId,UUID userId){
        MessageEntity message=messages.findById(messageId).orElseThrow(()->new IllegalArgumentException("Message introuvable"));
        if(!message.getRecipientId().equals(userId))throw new IllegalArgumentException("Seul le destinataire peut lire ce message");
        message.markRead();return message;
    }

    @Transactional public FeedbackEntity leaveFeedback(FeedbackRequest request){
        if(request.authorId().equals(request.targetId()))throw new IllegalArgumentException("Le feedback doit viser un autre utilisateur");
        return feedback.save(new FeedbackEntity(request.authorId(),request.targetId(),request.lessonReference(),request.rating(),request.comment()));
    }
    @Transactional(readOnly=true) public List<FeedbackEntity> feedbackForLesson(UUID lessonId){return feedback.findTop100ByLessonReferenceOrderByCreatedAtDesc(lessonId);}

    @Transactional public AlertEntity createAlert(AlertRequest request){return alerts.save(new AlertEntity(request.creatorId(),request.alertType(),request.lessonReference(),request.details().trim()));}
    @Transactional(readOnly=true) public List<AlertEntity> openAlerts(){return alerts.findTop100ByStatusOrderByCreatedAtDesc("OPEN");}
    @Transactional(readOnly=true) public List<AlertEntity> alertsByCreator(UUID userId){return alerts.findTop100ByCreatorIdOrderByCreatedAtDesc(userId);}
    @Transactional public AlertEntity acknowledge(UUID id){AlertEntity alert=requireAlert(id);alert.acknowledge();return alert;}
    @Transactional public AlertEntity resolve(UUID id){AlertEntity alert=requireAlert(id);alert.resolve();return alert;}
    /** Returns the current snapshot supplied by the configured weather port. */
    public WeatherPort.WeatherSnapshot weather(String area){return weather.current(area).orElseThrow(()->new IllegalStateException("Météo indisponible"));}
    private AlertEntity requireAlert(UUID id){return alerts.findById(id).orElseThrow(()->new IllegalArgumentException("Alerte introuvable"));}
}
