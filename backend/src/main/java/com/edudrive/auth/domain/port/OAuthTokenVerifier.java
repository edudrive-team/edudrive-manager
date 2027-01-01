package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.OAuthIdentity;
import java.util.Optional;

/** Vérifie un jeton d'identité émis par un fournisseur tiers. */
public interface OAuthTokenVerifier {
  /**
   * Vide si le jeton est refusé (signature, émetteur, destinataire, expiration). Échoue avec une
   * ApiException UNAVAILABLE si la vérification est impossible : fournisseur non configuré ou
   * injoignable. L'appelant contrôle emailVerified.
   */
  Optional<OAuthIdentity> verify(String idToken);
}
