package com.edudrive.notifications.web.controller;

import com.edudrive.common.web.M4Access;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.notifications.application.service.NotificationCenterService;
import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.web.dto.*;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Le centre et les préférences appartiennent au compte authentifié. */
@RestController @RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationCenterService center;
    public NotificationController(NotificationCenterService center) { this.center = center; }
    private UUID id(AuthenticatedUser me) { return M4Access.require(me).id(); }

    @GetMapping public List<NotificationResponse> list(@AuthenticationPrincipal AuthenticatedUser me) {
        return center.list(id(me)).stream().map(NotificationResponse::from).toList();
    }
    @PostMapping("/{id}/read") public NotificationResponse read(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser me) {
        return NotificationResponse.from(center.markRead(id(me), id));
    }
    public record TypePreference(
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Pattern(regexp="[A-Z_]{1,80}") String eventType,
        @jakarta.validation.constraints.NotNull NotificationChannel channel, boolean enabled) {}
    @GetMapping("/preferences/types") public List<NotificationCenterService.TypeSetting> types(@AuthenticationPrincipal AuthenticatedUser me) {
        return center.typeSettings(id(me));
    }
    @PutMapping("/preferences/types") public NotificationCenterService.TypeSetting type(
            @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody TypePreference request) {
        return center.setType(id(me), request.eventType(), request.channel(), request.enabled());
    }
    @GetMapping("/preferences") public List<PreferenceResponse> preferences(@AuthenticationPrincipal AuthenticatedUser me) {
        return center.preferences(id(me)).stream().map(PreferenceResponse::from).toList();
    }
    @PutMapping("/preferences") public PreferenceResponse preference(@AuthenticationPrincipal AuthenticatedUser me,
            @Valid @RequestBody PreferenceRequest request) {
        return PreferenceResponse.from(center.setPreference(id(me), request.channel(), request.enabled()));
    }
}
