package com.edudrive.notifications.web.controller;

import com.edudrive.notifications.application.service.NotificationCenterService;
import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationPreferenceEntity;
import com.edudrive.notifications.web.dto.NotificationResponse;
import com.edudrive.notifications.web.dto.PreferenceRequest;
import com.edudrive.notifications.web.dto.PreferenceResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

/** Expose le centre de notifications et les préférences par API HTTP. */
@RestController @RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationCenterService center;
    public NotificationController(NotificationCenterService center){this.center=center;}
    /** Retourne les notifications du destinataire. */
    /** Marque une notification comme lue. */
    @GetMapping public List<NotificationResponse> list(@RequestParam(name="userId") UUID userId){return center.list(userId).stream().map(NotificationResponse::from).toList();}
    @PostMapping("/{id}/read") public NotificationResponse read(@RequestParam(name="userId") UUID userId,@PathVariable("id") UUID id){return NotificationResponse.from(center.markRead(userId,id));}
    public record TypePreference(
        /** Liste les préférences par type. */
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="[A-Z_]{1,80}") String eventType,
        @jakarta.validation.constraints.NotNull NotificationChannel channel, boolean enabled) {}
    @GetMapping("/preferences/types") public List<NotificationCenterService.TypeSetting> types(@RequestParam UUID userId) {
        return center.typeSettings(userId);
    }
    /** Met à jour une préférence par type. */
    @PutMapping("/preferences/types") public NotificationCenterService.TypeSetting type(@RequestParam UUID userId,
            @Valid @RequestBody TypePreference request) {
        return center.setType(userId,request.eventType(),request.channel(),request.enabled());
    }
    /** Liste les préférences générales. */
    /** Met à jour la préférence générale d'un canal. */
    @GetMapping("/preferences") public List<PreferenceResponse> preferences(@RequestParam(name="userId") UUID userId){return center.preferences(userId).stream().map(PreferenceResponse::from).toList();}
    @PutMapping("/preferences") public PreferenceResponse preference(@RequestParam(name="userId") UUID userId,@Valid @RequestBody PreferenceRequest request){
        return PreferenceResponse.from(center.setPreference(userId,request.channel(),request.enabled()));
    }
}
