package com.edudrive.auth.application.service;

import com.edudrive.auth.domain.model.Base32;
import com.edudrive.auth.domain.model.Totp;
import com.edudrive.auth.domain.port.TotpStore;
import com.edudrive.security.ApiException;
import com.edudrive.security.SecretCipher;
import com.edudrive.security.TotpProperties;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.UserAccounts;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Double authentification TOTP (cahier §3.4.1). Le secret n'existe en clair qu'en mémoire, le
 * temps d'un calcul ; en base il est chiffré (SecretCipher). Les codes de secours sont hachés.
 */
@Service
// Un refus métier (ApiException) n'annule pas la transaction : la trace TOTP_FAILED doit rester.
@Transactional(noRollbackFor = ApiException.class)
public class TotpService {
  public static final int RECOVERY_CODES = 10;
  private static final int SECRET_BYTES = 20; // 160 bits, taille recommandée par la RFC 4226
  private static final String RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sans 0/O, 1/I

  /** Ce que l'admin doit saisir ou scanner dans son application. */
  public record Enrollment(String secret, String otpauthUri) {}

  private final TotpStore store;
  private final SecretCipher cipher;
  private final TotpProperties properties;
  private final AuthAudit audit;
  private final Clock clock;
  private final RefreshTokenService refreshTokens;
  private final UserAccounts users;
  private final LoginAttemptService attempts;
  private final SecureRandom random = new SecureRandom();

  public TotpService(
      TotpStore store,
      SecretCipher cipher,
      TotpProperties properties,
      AuthAudit audit,
      Clock clock,
      RefreshTokenService refreshTokens,
      UserAccounts users,
      LoginAttemptService attempts) {
    this.attempts = attempts;
    this.refreshTokens = refreshTokens;
    this.users = users;
    this.store = store;
    this.cipher = cipher;
    this.properties = properties;
    this.audit = audit;
    this.clock = clock;
  }

  public boolean enabled(UUID userId) {
    return store.state(userId).enabled();
  }

  /** Nouveau secret en attente ; refusé si le TOTP est déjà actif (le réinitialiser d'abord). */
  public Enrollment startEnrollment(UserAccount user) {
    if (store.state(user.id()).enabled())
      throw new ApiException(ApiException.Kind.CONFLICT, "TOTP_ALREADY_ENABLED", "Double authentification déjà active.");
    byte[] secret = new byte[SECRET_BYTES];
    random.nextBytes(secret);
    store.savePending(user.id(), cipher.encrypt(secret));
    String base32 = Base32.encode(secret);
    return new Enrollment(base32, uri(user, base32));
  }

  /** Premier code correct : TOTP activé, codes de secours renvoyés une seule fois. */
  public List<String> confirmEnrollment(UUID userId, String code) {
    var state = store.state(userId);
    if (!state.pending())
      throw new ApiException(ApiException.Kind.CONFLICT, "NO_PENDING_ENROLLMENT", "Aucune activation en cours.");
    var step = Totp.match(cipher.decrypt(state.encryptedSecret()), code, clock.instant(), null);
    if (step.isEmpty()) {
      audit.totpFailed(userId);
      throw invalidCode();
    }
    store.enable(userId, step.getAsLong());
    var codes = newRecoveryCodes(userId);
    audit.totpEnrolled(userId);
    return codes;
  }

  /** Code de l'application ; un code déjà utilisé est refusé (rejeu). */
  public boolean verify(UUID userId, String code) {
    var state = store.state(userId);
    if (!state.enabled()) return false;
    var step = Totp.match(cipher.decrypt(state.encryptedSecret()), code, clock.instant(), state.lastStep());
    boolean ok = step.isPresent() && store.acceptStep(userId, step.getAsLong());
    if (!ok) audit.totpFailed(userId);
    return ok;
  }

  /** Code de secours : utilisable une seule fois. */
  public boolean useRecoveryCode(UUID userId, String code) {
    if (code == null || !enabled(userId)) return false;
    boolean ok = store.consumeRecoveryCode(userId, hash(userId, normalize(code)));
    if (ok) audit.recoveryCodeUsed(userId, store.remainingRecoveryCodes(userId));
    else audit.totpFailed(userId);
    return ok;
  }

  /** Téléphone perdu : un autre administrateur réinitialise ; jamais soi-même. */
  public void reset(UUID actor, UUID userId) {
    if (actor.equals(userId))
      throw new ApiException(ApiException.Kind.FORBIDDEN, "SELF_TOTP_RESET",
          "Un autre administrateur doit réinitialiser votre double authentification.");
    if (users.findById(userId).isEmpty())
      throw new ApiException(ApiException.Kind.NOT_FOUND, "USER_NOT_FOUND", "Compte introuvable.");
    store.reset(userId);
    refreshTokens.revokeAll(userId); // il devra se reconnecter et réactiver le TOTP
    audit.totpReset(actor, userId);
  }

  /** Nouveaux codes de secours (les anciens deviennent invalides), sur présentation d'un code TOTP. */
  public List<String> regenerateRecoveryCodes(UUID userId, String code) {
    if (!enabled(userId)) throw invalidCode(); // rien à deviner, donc pas d'essai compté
    switch (attempts.attempt(userId, () -> verify(userId, code))) {
      case ACCEPTED -> attempts.succeeded(userId);
      case REFUSED -> throw invalidCode();
      case LOCKED ->
          throw new ApiException(
              ApiException.Kind.TOO_MANY_REQUESTS, "TEMPORARILY_LOCKED", "Trop d'échecs : réessayez plus tard.");
    }
    var codes = newRecoveryCodes(userId);
    audit.recoveryCodesRegenerated(userId);
    return codes;
  }

  public int remainingRecoveryCodes(UUID userId) {
    return store.remainingRecoveryCodes(userId);
  }

  private List<String> newRecoveryCodes(UUID userId) {
    var codes = new ArrayList<String>();
    var hashes = new ArrayList<String>();
    for (int i = 0; i < RECOVERY_CODES; i++) {
      var sb = new StringBuilder();
      for (int j = 0; j < 8; j++) {
        if (j == 4) sb.append('-');
        sb.append(RECOVERY_ALPHABET.charAt(random.nextInt(RECOVERY_ALPHABET.length())));
      }
      codes.add(sb.toString());
      hashes.add(hash(userId, normalize(sb.toString())));
    }
    store.replaceRecoveryCodes(userId, hashes);
    return codes;
  }

  private String hash(UUID userId, String normalized) {
    return cipher.fingerprint(userId + ":" + normalized);
  }

  private static String normalize(String code) {
    return code.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
  }

  /** otpauth://totp/Émetteur:compte?secret=…&issuer=… (format lu par les applications). */
  private String uri(UserAccount user, String base32) {
    String account = user.email() != null ? user.email() : user.phone();
    String issuer = properties.issuer();
    String label = enc(issuer) + ":" + enc(account);
    return "otpauth://totp/" + label + "?secret=" + base32 + "&issuer=" + enc(issuer)
        + "&algorithm=SHA1&digits=" + Totp.DIGITS + "&period=" + Totp.PERIOD_SECONDS;
  }

  private static String enc(String s) {
    return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
  }

  private static ApiException invalidCode() {
    return new ApiException(ApiException.Kind.INVALID, "INVALID_TOTP_CODE", "Code incorrect.");
  }
}
