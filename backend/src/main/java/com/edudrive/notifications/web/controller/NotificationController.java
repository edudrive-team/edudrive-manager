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

@RestController @RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationCenterService center;
    public NotificationController(NotificationCenterService center){this.center=center;}
    @GetMapping public List<NotificationResponse> list(@RequestParam(name="userId") UUID userId){return center.list(userId).stream().map(NotificationResponse::from).toList();}
    @PostMapping("/{id}/read") public NotificationResponse read(@RequestParam(name="userId") UUID userId,@PathVariable("id") UUID id){return NotificationResponse.from(center.markRead(userId,id));}
    @GetMapping("/preferences") public List<PreferenceResponse> preferences(@RequestParam(name="userId") UUID userId){return center.preferences(userId).stream().map(PreferenceResponse::from).toList();}
    @PutMapping("/preferences") public PreferenceResponse preference(@RequestParam(name="userId") UUID userId,@Valid @RequestBody PreferenceRequest request){
        return PreferenceResponse.from(center.setPreference(userId,request.channel(),request.enabled()));
    }
}
