package com.edudrive.communication.web.controller;

import com.edudrive.communication.application.service.CommunicationService;import com.edudrive.communication.infrastructure.persistence.entity.*;import com.edudrive.communication.web.dto.*;
import com.edudrive.fleet.application.port.WeatherPort;
import jakarta.validation.Valid;import org.springframework.http.HttpStatus;import org.springframework.web.bind.annotation.*;
import java.util.List;import java.util.UUID;

/** Expose les conversations, les feedbacks, les alertes et la météo par HTTP. */
@RestController @RequestMapping("/api/communication")
public class CommunicationController {
    private final CommunicationService communication;public CommunicationController(CommunicationService communication){this.communication=communication;}
    /** Retourne les messages du contexte demandé. */
    @GetMapping("/conversations/{contextType}/{contextId}")
    public List<MessageResponse> conversation(@PathVariable("contextType") String type,@PathVariable("contextId") UUID contextId,@RequestParam(name="userId") UUID userId){
        return communication.conversation(type,contextId,userId).stream().map(MessageResponse::from).toList();
    }
    /** Enregistre un message dans le contexte. */
    @PostMapping("/conversations/{contextType}/{contextId}/messages") @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@PathVariable("contextType") String type,@PathVariable("contextId") UUID contextId,
                                @Valid @RequestBody MessageRequest request,@RequestHeader("Idempotency-Key") String key){
        return MessageResponse.from(communication.sendMessage(type,contextId,request,key));
    }
    /** Marque un message comme lu. */
    /** Crée ou consulte les retours de séance. */
    /** Enregistre une alerte. */
    /** Liste les alertes ouvertes. */
    /** Liste les alertes du créateur. */
    /** Marque une alerte comme prise en charge. */
    /** Clôture une alerte. */
    @PostMapping("/messages/{messageId}/read") public MessageResponse read(@PathVariable("messageId") UUID id,@RequestParam(name="userId") UUID userId){return MessageResponse.from(communication.markRead(id,userId));}
    @PostMapping("/feedback") @ResponseStatus(HttpStatus.CREATED) public FeedbackResponse feedback(@Valid @RequestBody FeedbackRequest request){return FeedbackResponse.from(communication.leaveFeedback(request));}
    @GetMapping("/lessons/{lessonId}/feedback") public List<FeedbackResponse> feedback(@PathVariable("lessonId") UUID lessonId){return communication.feedbackForLesson(lessonId).stream().map(FeedbackResponse::from).toList();}
    @PostMapping("/alerts") @ResponseStatus(HttpStatus.CREATED) public AlertResponse alert(@Valid @RequestBody AlertRequest request){return AlertResponse.from(communication.createAlert(request));}
    @GetMapping("/alerts/open") public List<AlertResponse> openAlerts(){return communication.openAlerts().stream().map(AlertResponse::from).toList();}
    @GetMapping("/alerts") public List<AlertResponse> alerts(@RequestParam(name="userId") UUID userId){return communication.alertsByCreator(userId).stream().map(AlertResponse::from).toList();}
    @PostMapping("/alerts/{id}/acknowledge") public AlertResponse acknowledge(@PathVariable("id") UUID id){return AlertResponse.from(communication.acknowledge(id));}
    @PostMapping("/alerts/{id}/resolve") public AlertResponse resolve(@PathVariable("id") UUID id){return AlertResponse.from(communication.resolve(id));}
    public record Announcement(
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Size(min=1,max=500) List<UUID> recipients,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=160) String title,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=2000) String body,
            @jakarta.validation.constraints.NotNull UUID command) {}
    public record WeatherWarning(
            /** Diffuse une annonce aux destinataires indiqués. */
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=100) String area,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Size(min=1,max=500) List<UUID> recipients,
            @jakarta.validation.constraints.NotNull UUID command) {}
    @PostMapping("/announcements") public void announce(@Valid @RequestBody Announcement request) {
        communication.announce(request.recipients(), request.title(), request.body(), request.command());
    }
    /** Diffuse un avertissement lorsque les conditions météo sont défavorables. */
    @PostMapping("/weather/warnings") public WeatherPort.WeatherSnapshot warning(@Valid @RequestBody WeatherWarning request) {
        return communication.weatherWarning(request.area(), request.recipients(), request.command());
    }
    /** Retourne la météo de la ville demandée. */
    @GetMapping("/weather") public WeatherPort.WeatherSnapshot weather(@RequestParam(name="area") String area){return communication.weather(area);}
}
