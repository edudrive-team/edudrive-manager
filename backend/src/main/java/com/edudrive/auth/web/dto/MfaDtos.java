package com.edudrive.auth.web.dto;

import com.edudrive.auth.application.service.MfaChallengeIssuer;
import com.edudrive.auth.application.service.MfaService;
import com.edudrive.auth.web.dto.AuthDtos.SessionView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Base64;
import java.util.List;

public final class MfaDtos {
  private MfaDtos() {}

  /**
   * Réponse de /auth/login pour un admin : pas encore de session. step = TOTP (donner le code) ou
   * TOTP_ENROLLMENT (activer d'abord la double authentification).
   */
  public record MfaChallengeView(boolean mfaRequired, String step, String challengeToken, long expiresIn) {
    public static MfaChallengeView of(MfaChallengeIssuer.Issued c) {
      String step = switch (c.purpose()) {
        case VERIFY -> "TOTP";
        case ENROLL -> "TOTP_ENROLLMENT";
      };
      return new MfaChallengeView(true, step, c.token(), c.expiresInSeconds());
    }
  }

  public record ChallengeInput(@NotBlank @Size(max = 100) String challengeToken) {}

  /** code : 6 chiffres de l'application, ou un code de secours (ABCD-EF23). */
  public record CodeInput(
      @NotBlank @Size(max = 100) String challengeToken, @NotBlank @Size(max = 20) String code) {}

  public record TotpCodeInput(@NotBlank @Size(max = 20) String code) {}

  /** secret : à saisir à la main si le QR code ne peut pas être scanné. qrCode : image PNG (data URI). */
  public record EnrollmentView(String secret, String otpauthUri, String qrCode) {
    public static EnrollmentView of(MfaService.Enrollment e) {
      return new EnrollmentView(
          e.secret(), e.otpauthUri(), "data:image/png;base64," + Base64.getEncoder().encodeToString(e.qrPng()));
    }
  }

  /** Session ouverte, et codes de secours affichés une seule fois : à conserver hors du téléphone. */
  public record EnrolledView(SessionView session, List<String> recoveryCodes) {
    public static EnrolledView of(MfaService.EnrolledSession e) {
      return new EnrolledView(SessionView.of(e.session()), e.recoveryCodes());
    }
  }

  public record TotpStatusView(boolean enabled, int remainingRecoveryCodes) {}

  public record RecoveryCodesView(List<String> recoveryCodes) {}
}
