package com.edudrive.auth.web.controller;

import static com.edudrive.auth.web.dto.MfaDtos.*;

import com.edudrive.auth.application.service.TotpService;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "M1 - Authentification")
@SecurityRequirement(name = "bearerAuth")
public class TotpAccountController {
  private final TotpService totp;

  public TotpAccountController(TotpService totp) {
    this.totp = totp;
  }

  @GetMapping("/me/totp")
  @Operation(summary = "État de ma double authentification et codes de secours restants")
  public TotpStatusView status(@AuthenticationPrincipal AuthenticatedUser me) {
    return new TotpStatusView(totp.enabled(me.id()), totp.remainingRecoveryCodes(me.id()));
  }

  @PostMapping("/me/totp/recovery-codes")
  @Operation(
      summary = "Remplacer mes codes de secours (code TOTP exigé) ; les anciens ne valent plus",
      description = "400 INVALID_TOTP_CODE, puis 429 TEMPORARILY_LOCKED : mêmes essais que la connexion.")
  public RecoveryCodesView regenerate(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody TotpCodeInput in) {
    return new RecoveryCodesView(totp.regenerateRecoveryCodes(me.id(), in.code()));
  }

  @PostMapping("/admin/accounts/{id}/totp/reset")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Admin : réinitialiser le TOTP d'un autre admin (téléphone perdu) ; ferme ses sessions")
  public void reset(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
    totp.reset(me.id(), id);
  }
}
