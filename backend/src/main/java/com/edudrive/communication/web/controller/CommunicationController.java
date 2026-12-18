package com.edudrive.communication.web.controller;

import com.edudrive.communication.application.service.CommunicationService;import com.edudrive.communication.infrastructure.persistence.entity.*;import com.edudrive.communication.web.dto.*;
import com.edudrive.fleet.application.port.WeatherPort;
import jakarta.validation.Valid;import org.springframework.http.HttpStatus;import org.springframework.web.bind.annotation.*;
import java.util.List;import java.util.UUID;

/**
 * REST controller for the communication module. It translates HTTP input into application calls and serializes the returned data.
 */
@RestController @RequestMapping("/api/communication")
public class CommunicationController {
    private final CommunicationService communication;public CommunicationController(CommunicationService communication){this.communication=communication;}
    /** HTTP GET endpoint for /conversations/{contextType}/{contextId}. */
    @GetMapping("/conversations/{contextType}/{contextId}")
    public List<MessageResponse> conversation(@PathVariable("contextType") String type,@PathVariable("contextId") UUID contextId,@RequestParam(name="userId") UUID userId){
        return communication.conversation(type,contextId,userId).stream().map(MessageResponse::from).toList();
    }
    /** HTTP POST endpoint for /conversations/{contextType}/{contextId}/messages. */
    @PostMapping("/conversations/{contextType}/{contextId}/messages") @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@PathVariable("contextType") String type,@PathVariable("contextId") UUID contextId,
                                @Valid @RequestBody MessageRequest request,@RequestHeader("Idempotency-Key") String key){
        return MessageResponse.from(communication.sendMessage(type,contextId,request,key));
    }
    /** HTTP POST endpoint for /messages/{messageId}/read. */
    @PostMapping("/messages/{messageId}/read") public MessageResponse read(@PathVariable("messageId") UUID id,@RequestParam(name="userId") UUID userId){return MessageResponse.from(communication.markRead(id,userId));}
    /** HTTP POST endpoint for /feedback. */
    @PostMapping("/feedback") @ResponseStatus(HttpStatus.CREATED) public FeedbackResponse feedback(@Valid @RequestBody FeedbackRequest request){return FeedbackResponse.from(communication.leaveFeedback(request));}
    /** HTTP GET endpoint for /lessons/{lessonId}/feedback. */
    @GetMapping("/lessons/{lessonId}/feedback") public List<FeedbackResponse> feedback(@PathVariable("lessonId") UUID lessonId){return communication.feedbackForLesson(lessonId).stream().map(FeedbackResponse::from).toList();}
    /** HTTP POST endpoint for /alerts. */
    @PostMapping("/alerts") @ResponseStatus(HttpStatus.CREATED) public AlertResponse alert(@Valid @RequestBody AlertRequest request){return AlertResponse.from(communication.createAlert(request));}
    /** HTTP GET endpoint for /alerts/open. */
    @GetMapping("/alerts/open") public List<AlertResponse> openAlerts(){return communication.openAlerts().stream().map(AlertResponse::from).toList();}
    /** HTTP GET endpoint for /alerts. */
    @GetMapping("/alerts") public List<AlertResponse> alerts(@RequestParam(name="userId") UUID userId){return communication.alertsByCreator(userId).stream().map(AlertResponse::from).toList();}
    /** HTTP POST endpoint for /alerts/{id}/acknowledge. */
    @PostMapping("/alerts/{id}/acknowledge") public AlertResponse acknowledge(@PathVariable("id") UUID id){return AlertResponse.from(communication.acknowledge(id));}
    /** HTTP POST endpoint for /alerts/{id}/resolve. */
    @PostMapping("/alerts/{id}/resolve") public AlertResponse resolve(@PathVariable("id") UUID id){return AlertResponse.from(communication.resolve(id));}
    /** HTTP GET endpoint for /weather. */
    @GetMapping("/weather") public WeatherPort.WeatherSnapshot weather(@RequestParam(name="area") String area){return communication.weather(area);}
}
