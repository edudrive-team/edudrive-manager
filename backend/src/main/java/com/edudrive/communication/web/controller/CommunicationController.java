package com.edudrive.communication.web.controller;

import com.edudrive.common.web.M4Access;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.communication.application.service.CommunicationAccess;
import com.edudrive.communication.application.service.CommunicationService;
import com.edudrive.communication.web.dto.*;
import com.edudrive.fleet.application.port.WeatherPort;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Les identités d'auteur et de lecteur sont fournies par le JWT. */
@RestController @RequestMapping("/api/communication")
public class CommunicationController {
    private final CommunicationService communication;
    private final CommunicationAccess access;
    public CommunicationController(CommunicationService communication, CommunicationAccess access) {
        this.communication = communication; this.access = access;
    }
    @GetMapping("/conversations/{contextType}/{contextId}")
    public List<MessageResponse> conversation(@PathVariable String contextType, @PathVariable UUID contextId,
            @AuthenticationPrincipal AuthenticatedUser me) {
        access.check(me, contextType, contextId, null);
        return communication.conversation(contextType, contextId, me.id()).stream().map(MessageResponse::from).toList();
    }
    @PostMapping("/conversations/{contextType}/{contextId}/messages") @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@PathVariable String contextType, @PathVariable UUID contextId,
            @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody MessageRequest request,
            @RequestHeader("Idempotency-Key") String key) {
        access.check(me, contextType, contextId, request.recipientId());
        return MessageResponse.from(communication.sendMessage(me.id(), contextType, contextId, request, key));
    }
    @PostMapping("/messages/{messageId}/read")
    public MessageResponse read(@PathVariable UUID messageId, @AuthenticationPrincipal AuthenticatedUser me) {
        return MessageResponse.from(communication.markRead(messageId, M4Access.require(me).id()));
    }
    @PostMapping("/feedback") @ResponseStatus(HttpStatus.CREATED)
    public FeedbackResponse feedback(@AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody FeedbackRequest request) {
        M4Access.require(me);
        if (request.lessonReference() != null) access.check(me, "LESSON", request.lessonReference(), request.targetId());
        else M4Access.requireStaff(me);
        return FeedbackResponse.from(communication.leaveFeedback(me.id(), request));
    }
    @GetMapping("/lessons/{lessonId}/feedback")
    public List<FeedbackResponse> feedback(@PathVariable UUID lessonId, @AuthenticationPrincipal AuthenticatedUser me) {
        access.check(me, "LESSON", lessonId, null);
        return communication.feedbackForLesson(lessonId).stream()
            .filter(f -> M4Access.staff(me) || f.getAuthorId().equals(me.id()) || f.getTargetId().equals(me.id()))
            .map(FeedbackResponse::from).toList();
    }
    @PostMapping("/alerts") @ResponseStatus(HttpStatus.CREATED)
    public AlertResponse alert(@AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody AlertRequest request) {
        M4Access.require(me);
        if (request.lessonReference() != null) access.check(me, "LESSON", request.lessonReference(), null);
        return AlertResponse.from(communication.createAlert(me.id(), request));
    }
    @GetMapping("/alerts/open") public List<AlertResponse> openAlerts(@AuthenticationPrincipal AuthenticatedUser me) {
        M4Access.requireStaff(me);
        return communication.openAlerts().stream().map(AlertResponse::from).toList();
    }
    @GetMapping("/alerts") public List<AlertResponse> alerts(@AuthenticationPrincipal AuthenticatedUser me) {
        return communication.alertsByCreator(M4Access.require(me).id()).stream().map(AlertResponse::from).toList();
    }
    @PostMapping("/alerts/{id}/acknowledge") public AlertResponse acknowledge(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser me) {
        M4Access.requireStaff(me); return AlertResponse.from(communication.acknowledge(id));
    }
    @PostMapping("/alerts/{id}/resolve") public AlertResponse resolve(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser me) {
        M4Access.requireStaff(me); return AlertResponse.from(communication.resolve(id));
    }
    public record Announcement(@NotNull @Size(min=1,max=500) List<UUID> recipients,
            @NotBlank @Size(max=160) String title, @NotBlank @Size(max=2000) String body, @NotNull UUID command) {}
    public record WeatherWarning(@NotBlank @Size(max=100) String area,
            @NotNull @Size(min=1,max=500) List<UUID> recipients, @NotNull UUID command) {}
    @PostMapping("/announcements") public void announce(@AuthenticationPrincipal AuthenticatedUser me,
            @Valid @RequestBody Announcement request) {
        M4Access.requireStaff(me);
        communication.announce(request.recipients(), request.title(), request.body(), request.command());
    }
    @PostMapping("/weather/warnings") public WeatherPort.WeatherSnapshot warning(@AuthenticationPrincipal AuthenticatedUser me,
            @Valid @RequestBody WeatherWarning request) {
        M4Access.requireStaff(me);
        return communication.weatherWarning(request.area(), request.recipients(), request.command());
    }
    @GetMapping("/weather") public WeatherPort.WeatherSnapshot weather(@AuthenticationPrincipal AuthenticatedUser me,
            @RequestParam String area) {
        M4Access.require(me); return communication.weather(area);
    }
}
