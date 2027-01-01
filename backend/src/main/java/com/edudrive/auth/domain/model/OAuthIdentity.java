package com.edudrive.auth.domain.model;

/**
 * Identité prouvée par un jeton déjà vérifié. subject est le seul identifiant stable ; email,
 * givenName et familyName peuvent être null.
 */
public record OAuthIdentity(
    OAuthProvider provider,
    String subject,
    String email,
    boolean emailVerified,
    String givenName,
    String familyName) {

  /** Ni email ni nom dans un journal. */
  @Override
  public String toString() {
    return "OAuthIdentity[provider=" + provider + "]";
  }
}
