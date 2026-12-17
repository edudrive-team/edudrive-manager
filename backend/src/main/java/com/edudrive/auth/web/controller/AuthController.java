package com.edudrive.auth.web.controller;

import static com.edudrive.auth.web.dto.AuthDtos.*;

import com.edudrive.auth.application.service.AuthService;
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

  public AuthController(AuthService auth) {
    this.auth = auth;
  }

  @PostMapping("/login")
  @Operation(summary = "Se connecter par email ou téléphone")
  public SessionView login(@Valid @RequestBody LoginInput input) {
    return SessionView.of(auth.login(input.identifier(), input.password()));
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
