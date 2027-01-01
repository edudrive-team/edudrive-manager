package com.edudrive.auth.web.controller;

import static com.edudrive.auth.web.dto.AuthDtos.*;

import com.edudrive.auth.application.service.OAuthLoginService;
import com.edudrive.auth.web.dto.MfaDtos.MfaChallengeView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Connexion par un fournisseur d'identité tiers (cahier §3.1.1). */
@RestController
@RequestMapping("/api/v1/auth/oauth")
@Tag(name = "M1 - Authentification")
public class OAuthController {
  private final OAuthLoginService oauth;

  public OAuthController(OAuthLoginService oauth) {
    this.oauth = oauth;
  }

  @PostMapping("/google")
  @Operation(
      summary = "Se connecter avec Google",
      description =
          "idToken : jeton d'identité remis par Google à l'application. Sans compte à cet email, un"
              + " compte élève actif est créé (accountCreated=true) ; sa catégorie se choisit dans le"
              + " profil. Un administrateur reçoit un jeton d'étape, comme avec /auth/login.")
  @ApiResponse(
      responseCode = "200",
      content =
          @Content(schema = @Schema(oneOf = {OAuthSessionView.class, MfaChallengeView.class})))
  public Object google(@Valid @RequestBody OAuthInput in) {
    var outcome = oauth.login(in.idToken());
    return outcome.login().session() != null
        ? OAuthSessionView.of(outcome.login().session(), outcome.accountCreated())
        : MfaChallengeView.of(outcome.login().challenge());
  }
}
