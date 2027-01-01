package com.edudrive.auth.application.service;

import com.edudrive.auth.application.service.AuthService.Session;
import com.edudrive.auth.application.service.LoginAttemptService.Confirmation;
import com.edudrive.auth.domain.model.MfaChallenge;
import com.edudrive.auth.domain.model.MfaChallenge.Purpose;
import com.edudrive.auth.domain.port.MfaChallenges;
import com.edudrive.auth.domain.port.QrCodeRenderer;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;

/**
 * Second facteur de l'administrateur (cahier §3.4.1) : avec le jeton d'étape reçu après le mot de
 * passe, l'admin donne son code TOTP (ou un code de secours), ou active le TOTP s'il ne l'a pas
 * encore. La session n'est ouverte qu'à ce moment-là.
 */
@Service
public class MfaService {
  public record Enrollment(String secret, String otpauthUri, byte[] qrPng) {}

  public record EnrolledSession(Session session, List<String> recoveryCodes) {}

  private final MfaChallenges challenges;
  private final UserAccounts users;
  private final TotpService totp;
  private final LoginAttemptService attempts;
  private final AuthService auth;
  private final OffHoursWatch offHours;
  private final QrCodeRenderer qr;
  private final AuthAudit audit;
  private final Clock clock;

  public MfaService(
      MfaChallenges challenges,
      UserAccounts users,
      TotpService totp,
      LoginAttemptService attempts,
      AuthService auth,
      OffHoursWatch offHours,
      QrCodeRenderer qr,
      AuthAudit audit,
      Clock clock) {
    this.challenges = challenges;
    this.users = users;
    this.totp = totp;
    this.attempts = attempts;
    this.auth = auth;
    this.offHours = offHours;
    this.qr = qr;
    this.audit = audit;
    this.clock = clock;
  }

  /** Code de l'application (6 chiffres) ou code de secours. */
  public Session verify(String token, String code) {
    var challenge = challenge(token, Purpose.VERIFY);
    UserAccount admin = admin(challenge);
    String given = code == null ? "" : code.strip();
    boolean totpCode = given.matches("\\d{6}");
    switch (attempts.attempt(
        admin.id(),
        () -> totpCode ? totp.verify(admin.id(), given) : totp.useRecoveryCode(admin.id(), given))) {
      case ACCEPTED -> {}
      case REFUSED ->
          throw new ApiException(ApiException.Kind.UNAUTHENTICATED, "INVALID_TOTP_CODE", "Code incorrect.");
      case LOCKED -> throw locked();
    }
    consume(challenge);
    audit.mfaVerified(admin.id(), totpCode ? "TOTP" : "RECOVERY_CODE");
    return finish(admin);
  }

  /** Première connexion de l'admin : secret et QR code à scanner. Rappeler l'étape remplace le secret. */
  public Enrollment enrollment(String token) {
    UserAccount admin = admin(challenge(token, Purpose.ENROLL));
    var e = totp.startEnrollment(admin);
    return new Enrollment(e.secret(), e.otpauthUri(), qr.png(e.otpauthUri()));
  }

  /** Premier code correct : TOTP activé, session ouverte, codes de secours remis une seule fois. */
  public EnrolledSession confirmEnrollment(String token, String code) {
    var challenge = challenge(token, Purpose.ENROLL);
    UserAccount admin = admin(challenge);
    var recovery = new ArrayList<String>();
    var refusal = new AtomicReference<ApiException>();
    var outcome =
        attempts.attempt(
            admin.id(),
            () -> {
              try {
                return recovery.addAll(totp.confirmEnrollment(admin.id(), code));
              } catch (ApiException e) {
                if (!"INVALID_TOTP_CODE".equals(e.getCode())) throw e;
                refusal.set(e); // l'essai doit être enregistré avant de refuser
                return false;
              }
            });
    if (outcome == Confirmation.LOCKED) throw locked();
    if (outcome == Confirmation.REFUSED) throw refusal.get();
    consume(challenge);
    audit.mfaVerified(admin.id(), "TOTP");
    return new EnrolledSession(finish(admin), recovery);
  }

  private Session finish(UserAccount admin) {
    attempts.succeeded(admin.id());
    var session = auth.open(admin);
    offHours.loggedIn(admin); // une fois par connexion, quand la session est vraiment ouverte
    return session;
  }

  private MfaChallenge challenge(String token, Purpose expected) {
    if (token == null || token.isBlank()) throw invalidChallenge();
    return challenges
        .findByTokenHash(MfaChallengeIssuer.hash(token))
        .filter(c -> c.purpose() == expected && c.usableAt(clock.instant()))
        .orElseThrow(MfaService::invalidChallenge);
  }

  /** Le compte est relu : désactivé, rétrogradé ou bloqué entre-temps, l'étape est refusée. */
  private UserAccount admin(MfaChallenge challenge) {
    UserAccount user =
        users.findById(challenge.userId())
            .filter(u -> u.status() == UserStatus.ACTIVE && u.role() == UserRole.ADMIN)
            .orElseThrow(MfaService::invalidChallenge);
    if (attempts.locked(user))
      throw locked();
    return user;
  }

  private static ApiException locked() {
    return new ApiException(
        ApiException.Kind.UNAUTHENTICATED, "TEMPORARILY_LOCKED", "Trop d'échecs : réessayez plus tard.");
  }

  /** Usage unique : deux requêtes simultanées avec le même jeton n'ouvrent qu'une session. */
  private void consume(MfaChallenge challenge) {
    if (!challenges.markUsed(challenge.id(), clock.instant())) throw invalidChallenge();
  }

  private static ApiException invalidChallenge() {
    return new ApiException(
        ApiException.Kind.UNAUTHENTICATED,
        "INVALID_MFA_CHALLENGE",
        "Étape de connexion expirée ou invalide : reconnectez-vous.");
  }
}
