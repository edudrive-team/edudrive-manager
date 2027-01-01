package com.edudrive.auth.web.controller;

import com.edudrive.auth.application.service.PasswordChangeService;
import com.edudrive.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me/password")
@Tag(name = "M1 - Profil")
@SecurityRequirement(name = "bearerAuth")
public class PasswordController {
  public record PasswordChangeInput(
      @NotBlank @Size(max = 200) String currentPassword,
      @NotBlank @Size(max = 200) String newPassword) {}

  private final PasswordChangeService passwords;

  public PasswordController(PasswordChangeService passwords) {
    this.passwords = passwords;
  }

  @PutMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Operation(
      summary = "Changer son mot de passe ; ferme toutes les sessions",
      description =
          "400 INVALID_PASSWORD, puis 429 TEMPORARILY_LOCKED : mêmes essais que la connexion et le profil."
              + " 409 NO_PASSWORD : compte ouvert avec Google, sans mot de passe choisi.")
  public void change(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody PasswordChangeInput in) {
    passwords.change(me.id(), in.currentPassword(), in.newPassword());
  }
}
