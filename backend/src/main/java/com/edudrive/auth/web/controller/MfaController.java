package com.edudrive.auth.web.controller;

import static com.edudrive.auth.web.dto.MfaDtos.*;

import com.edudrive.auth.application.service.MfaService;
import com.edudrive.auth.web.dto.AuthDtos.SessionView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Second facteur de l'administrateur, avec le jeton d'étape reçu de /auth/login. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "M1 - Authentification")
public class MfaController {
  private final MfaService mfa;

  public MfaController(MfaService mfa) {
    this.mfa = mfa;
  }

  @PostMapping("/login/totp")
  @Operation(summary = "Admin : terminer la connexion avec le code TOTP ou un code de secours")
  public SessionView verify(@Valid @RequestBody CodeInput in) {
    return SessionView.of(mfa.verify(in.challengeToken(), in.code()));
  }

  @PostMapping("/totp/enrollment")
  @Operation(summary = "Admin, première connexion : obtenir le secret et le QR code à scanner")
  public EnrollmentView enrollment(@Valid @RequestBody ChallengeInput in) {
    return EnrollmentView.of(mfa.enrollment(in.challengeToken()));
  }

  @PostMapping("/totp/enrollment/confirm")
  @Operation(summary = "Admin : confirmer avec un premier code ; ouvre la session, remet les codes de secours")
  public EnrolledView confirm(@Valid @RequestBody CodeInput in) {
    return EnrolledView.of(mfa.confirmEnrollment(in.challengeToken(), in.code()));
  }
}
