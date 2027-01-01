package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.OAuthProvider;
import java.util.Optional;
import java.util.UUID;

/** Liaisons entre un compte EduDrive et un compte chez un fournisseur d'identité. */
public interface OAuthIdentities {
  Optional<UUID> findUserId(OAuthProvider provider, String subject);

  /** Compte du fournisseur déjà lié à cet utilisateur. */
  Optional<String> findSubject(OAuthProvider provider, UUID userId);

  /** Échoue avec DataIntegrityViolationException si l'un des deux comptes est déjà lié. */
  void link(OAuthProvider provider, String subject, UUID userId);
}
