package com.edudrive.users.domain.model;

import java.time.Duration;
import java.time.Instant;

/** Règle de verrouillage temporaire, indépendante du statut LOCKED posé par un administrateur. */
public record LoginGuard(int failedAttempts, Instant lockedUntil) {
  public static final LoginGuard CLEAR = new LoginGuard(0, null);

  public boolean isLocked(Instant now) {
    return lockedUntil != null && now.isBefore(lockedUntil);
  }

  /**
   * Un échec pendant le blocage ne le prolonge pas : sinon un tiers pourrait bloquer un compte
   * indéfiniment. Après un blocage terminé, le décompte repart de zéro.
   */
  public LoginGuard fail(Instant now, int maxAttempts, Duration lockDuration) {
    if (isLocked(now)) return this;
    int attempts = (lockedUntil == null ? failedAttempts : 0) + 1;
    return new LoginGuard(attempts, attempts >= maxAttempts ? now.plus(lockDuration) : null);
  }
}
