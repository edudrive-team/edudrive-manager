package com.edudrive.auth.domain.model;

import java.time.Instant;

/**
 * Identité prouvée par un jeton déjà vérifié. subject est le seul identifiant stable ; email,
 * givenName et familyName peuvent être null. authenticatedAt : moment de la connexion chez le
 * fournisseur.
 */
public record OAuthIdentity(
    OAuthProvider provider,
    String subject,
    String email,
    boolean emailVerified,
    String givenName,
    String familyName,
    Instant authenticatedAt) {

  /** Ni email ni nom dans un journal. */
  @Override
  public String toString() {
    return "OAuthIdentity[provider=" + provider + "]";
  }
}
