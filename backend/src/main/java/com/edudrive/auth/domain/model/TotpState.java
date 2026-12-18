package com.edudrive.auth.domain.model;

/** État TOTP d'un compte : secret chiffré (ou null), activé ou en cours d'activation, dernier pas. */
public record TotpState(String encryptedSecret, boolean enabled, Long lastStep) {
  public static final TotpState NONE = new TotpState(null, false, null);

  public boolean pending() {
    return encryptedSecret != null && !enabled;
  }
}
