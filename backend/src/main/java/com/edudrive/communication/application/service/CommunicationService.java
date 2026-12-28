package com.edudrive.communication.application.service;

import com.edudrive.communication.infrastructure.persistence.entity.*;
import com.edudrive.communication.infrastructure.persistence.repository.*;
import com.edudrive.communication.web.dto.*;
import com.edudrive.fleet.application.port.WeatherPort;
import com.edudrive.notifications.application.service.NotificationDispatcher;
import com.edudrive.notifications.application.service.StaffNotificationService;
import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import java.util.List;import java.util.UUID;

/** Orchestre les conversations, les retours, les annonces, les alertes et les demandes météo. */
@Service
public class CommunicationService {
    private final MessageJpaRepository messages;private final FeedbackJpaRepository feedback;private final AlertJpaRepository alerts;
    private final NotificationDispatcher notifications;private final WeatherPort weather;
    private final StaffNotificationService staff;
    public CommunicationService(MessageJpaRepository messages,FeedbackJpaRepository feedback,AlertJpaRepository alerts,
                                NotificationDispatcher notifications,WeatherPort weather,StaffNotificationService staff){this.messages=messages;this.feedback=feedback;this.alerts=alerts;this.notifications=notifications;this.weather=weather;this.staff=staff;}

    /** Enregistre le message dans son contexte et prévient le destinataire. */
    @Transactional
    public MessageEntity sendMessage(String contextType,UUID contextId,MessageRequest request,String key){
        String type=contextType.toUpperCase(java.util.Locale.ROOT);
        if(!List.of("DOSSIER","LESSON").contains(type))throw new IllegalArgumentException("Contexte autorisé : DOSSIER ou LESSON");
        if(request.senderId().equals(request.recipientId()))throw new IllegalArgumentException("Un message doit avoir un autre destinataire");
        if(key==null||key.isBlank()||key.length()>152)throw new IllegalArgumentException("Clé d'idempotence requise (152 caractères maximum)");
        // Le rejeu d'un message retrouve l'enregistrement associé à la commande.
        MessageEntity message=messages.findByIdempotencyKey(key).orElseGet(()->messages.save(new MessageEntity(request.senderId(),request.recipientId(),type,contextId,request.body().trim(),key)));
        if(!message.getContextType().equals(type)||!message.getContextId().equals(contextId)||!message.getSenderId().equals(request.senderId())||!message.getRecipientId().equals(request.recipientId()))throw new IllegalArgumentException("Clé d'idempotence réutilisée pour une autre conversation");
        notifications.enqueue(request.recipientId(),"MESSAGE","Nouveau message",request.body().trim(),"message:"+key);
        return message;
    }

    /** Charge les messages du contexte pour la personne demandée. */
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

    @Transactional public AlertEntity createAlert(AlertRequest request){
        if ((request.latitude() == null) != (request.longitude() == null))
            throw new IllegalArgumentException("Les deux coordonnées sont requises ensemble.");
        var alert = alerts.save(new AlertEntity(request.creatorId(), request.alertType(),
            request.lessonReference(), request.details().trim(), request.latitude(), request.longitude()));
        // Les urgences et incidents sont transmis au secrétariat.
        if ("EMERGENCY".equals(request.alertType()) || "FLEET".equals(request.alertType()))
            staff.supervisors(request.alertType(), "Alerte " + request.alertType(),
                request.details().trim() + (request.latitude() == null ? "" :
                    " · " + request.latitude() + ", " + request.longitude()),
                "communication-alert:" + alert.getId(), false);
        return alert;
    }

    @Transactional public void announce(List<UUID> recipients, String title, String body, UUID command) {
        for (var recipient : new java.util.HashSet<>(recipients))
            notifications.enqueue(recipient, "ANNOUNCEMENT", title, body, "announcement:" + command + ":" + recipient);
    }

    @Transactional public WeatherPort.WeatherSnapshot weatherWarning(String area, List<UUID> recipients, UUID command) {
        var snapshot = weather(area);
        if (!List.of("THUNDERSTORM", "FOG", "SEVERE_PRECIPITATION").contains(snapshot.condition()))
            throw new IllegalArgumentException("Aucune condition défavorable détectée.");
        for (var recipient : new java.util.HashSet<>(recipients))
            notifications.enqueue(recipient, "WEATHER", "Météo défavorable",
                "Conditions défavorables à " + snapshot.area() + ". Un report sans pénalité peut être demandé.",
                "weather:" + command + ":" + recipient);
        return snapshot;
    }
    @Transactional(readOnly=true) public List<AlertEntity> openAlerts(){return alerts.findTop100ByStatusOrderByCreatedAtDesc("OPEN");}
    @Transactional(readOnly=true) public List<AlertEntity> alertsByCreator(UUID userId){return alerts.findTop100ByCreatorIdOrderByCreatedAtDesc(userId);}
    @Transactional public AlertEntity acknowledge(UUID id){AlertEntity alert=requireAlert(id);alert.acknowledge();return alert;}
    @Transactional public AlertEntity resolve(UUID id){AlertEntity alert=requireAlert(id);alert.resolve();return alert;}
    public WeatherPort.WeatherSnapshot weather(String area){return weather.current(area).orElseThrow(()->new IllegalStateException("Météo indisponible"));}
    private AlertEntity requireAlert(UUID id){return alerts.findById(id).orElseThrow(()->new IllegalArgumentException("Alerte introuvable"));}
}
