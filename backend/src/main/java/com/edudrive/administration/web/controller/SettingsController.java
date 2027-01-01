package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.SchoolSettingsService;
import com.edudrive.administration.web.dto.SettingsDtos.SchoolInfoView;
import com.edudrive.administration.web.dto.SettingsDtos.SettingsInput;
import com.edudrive.administration.web.dto.SettingsDtos.SettingsView;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Configuration de l'auto-école (cahier §3.4.2). Droits dans SecurityConfig. */
@RestController
@Tag(name = "M1 - Configuration de l'auto-école")
public class SettingsController {
  private final SchoolSettingsService settings;

  public SettingsController(SchoolSettingsService settings) {
    this.settings = settings;
  }

  @GetMapping("/api/v1/school")
  @Operation(summary = "Informations publiques de l'auto-école (nom, contact, horaires, lieux de rendez-vous)")
  public SchoolInfoView publicInfo() {
    return SchoolInfoView.of(settings.current());
  }

  @GetMapping("/api/v1/admin/settings")
  @SecurityRequirement(name = "bearerAuth")
  @Operation(summary = "Configuration complète (secrétariat et admin)")
  public SettingsView get() {
    return SettingsView.of(settings.current());
  }

  @PutMapping("/api/v1/admin/settings")
  @SecurityRequirement(name = "bearerAuth")
  @Operation(summary = "Modifier la configuration (admin) ; expectedVersion obligatoire")
  public SettingsView update(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody SettingsInput in) {
    return SettingsView.of(
        settings.update(
            me.id(),
            new SchoolSettingsService.Draft(
                in.name(), in.address(), in.phone(), in.email(), in.hours(), in.requiredDocuments(),
                in.lowBalanceMinutes(), in.expiringWithinDays(), in.points(), in.reminderDays()),
            in.expectedVersion()));
  }
}
