package com.edudrive.auth.web.controller;

import static com.edudrive.auth.web.dto.AuthDtos.*;

import com.edudrive.auth.web.dto.MfaDtos.MfaChallengeView;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import com.edudrive.auth.application.service.AuthService;
import com.edudrive.auth.application.service.PasswordResetService;
import com.edudrive.auth.application.service.RegistrationService;
import com.edudrive.auth.application.service.RegistrationService.Registration;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "M1 - Authentification")
public class AuthController {
  private final AuthService auth;
  private final RegistrationService registrations;
  private final PasswordResetService resets;

  public AuthController(
      AuthService auth, RegistrationService registrations, PasswordResetService resets) {
    this.resets = resets;
    this.auth = auth;
    this.registrations = registrations;
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Inscrire un élève ; un code d'activation lui est envoyé")
  public MessageView register(@Valid @RequestBody RegisterInput i) {
    registrations.register(
        new Registration(
            i.identifier(), i.password(), i.firstName(), i.lastName(), i.licenseCategory()));
    return new MessageView(
        "Si ce contact n'a pas déjà un compte, un code d'activation vient de lui être envoyé."
            + " Sinon, se connecter ou réinitialiser le mot de passe.");
  }

  @PostMapping("/activate")
  @Operation(summary = "Activer le compte avec le code reçu et le mot de passe, puis le connecter")
  public SessionView activate(@Valid @RequestBody ActivateInput i) {
    return SessionView.of(registrations.activate(i.identifier(), i.code(), i.password()));
  }

  @PostMapping("/activation-code")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Demander un nouveau code d'activation (un par minute)")
  public MessageView resendActivationCode(@Valid @RequestBody ResendInput i) {
    registrations.resendCode(i.identifier());
    return new MessageView("Si un compte est en attente d'activation, un code vient d'être envoyé.");
  }

  @PostMapping("/login")
  @Operation(
      summary = "Se connecter par email ou téléphone",
      description =
          "Renvoie une session (SessionView). Pour un administrateur, renvoie à la place un jeton"
              + " d'étape (MfaChallengeView, mfaRequired=true) : la session s'obtient ensuite avec"
              + " /auth/login/totp, ou /auth/totp/enrollment puis /confirm à la première connexion.")
  @ApiResponse(
      responseCode = "200",
      content =
          @Content(schema = @Schema(oneOf = {SessionView.class, MfaChallengeView.class})))
  public Object login(@Valid @RequestBody LoginInput input) {
    var outcome = auth.login(input.identifier(), input.password());
    return outcome.session() != null
        ? SessionView.of(outcome.session())
        : MfaChallengeView.of(outcome.challenge());
  }

  @PostMapping("/password-reset/request")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Operation(summary = "Mot de passe oublié : recevoir un code (un par minute)")
  public MessageView requestPasswordReset(@Valid @RequestBody ResendInput i) {
    resets.request(i.identifier());
    return new MessageView("Si un compte actif correspond, un code vient de lui être envoyé.");
  }

  @PostMapping("/password-reset/confirm")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Choisir un nouveau mot de passe avec le code ; ferme toutes les sessions")
  public void confirmPasswordReset(@Valid @RequestBody PasswordResetInput i) {
    resets.confirm(i.identifier(), i.code(), i.newPassword());
  }

  @PostMapping("/refresh")
  @Operation(summary = "Échanger un refresh token, à usage unique, contre de nouveaux jetons")
  public SessionView refresh(@Valid @RequestBody RefreshInput input) {
    return SessionView.of(auth.refresh(input.refreshToken()));
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(summary = "Fermer la session associée au refresh token")
  public void logout(@Valid @RequestBody RefreshInput input) {
    auth.logout(input.refreshToken());
  }
}
