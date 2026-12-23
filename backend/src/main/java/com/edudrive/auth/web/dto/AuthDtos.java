package com.edudrive.auth.web.dto;

import com.edudrive.auth.application.service.AuthService.Session;
import com.edudrive.users.domain.model.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
  private AuthDtos() {}

  /** identifier : email ou numéro de téléphone. */
  public record LoginInput(
      @NotBlank @Size(max = 255) String identifier, @NotBlank @Size(max = 200) String password) {}

  /** identifier : email ou téléphone, auquel le code d'activation est envoyé. */
  public record RegisterInput(
      @NotBlank @Size(max = 255) String identifier,
      @NotBlank @Size(max = 200) String password,
      @NotBlank @Size(max = 100) String firstName,
      @NotBlank @Size(max = 100) String lastName,
      @NotBlank @Size(max = 30) String licenseCategory) {}

  public record ActivateInput(
      @NotBlank @Size(max = 255) String identifier,
      @NotNull @Pattern(regexp = "\\d{6}", message = "6 chiffres attendus") String code,
      @NotBlank @Size(max = 200) String password) {}

  public record ResendInput(@NotBlank @Size(max = 255) String identifier) {}

  public record PasswordResetInput(
      @NotBlank @Size(max = 255) String identifier,
      @NotNull @Pattern(regexp = "\\d{6}", message = "6 chiffres attendus") String code,
      @NotBlank @Size(max = 200) String newPassword) {}

  public record MessageView(String message) {}

  public record RefreshInput(@NotBlank @Size(max = 200) String refreshToken) {}

  public record UserView(UUID id, String firstName, String lastName, UserRole role) {}

  public record SessionView(
      String tokenType, String accessToken, long expiresIn, String refreshToken, UserView user) {
    public static SessionView of(Session s) {
      var u = s.user();
      return new SessionView(
          "Bearer",
          s.accessToken(),
          s.expiresInSeconds(),
          s.refreshToken(),
          new UserView(u.id(), u.firstName(), u.lastName(), u.role()));
    }
  }
}
