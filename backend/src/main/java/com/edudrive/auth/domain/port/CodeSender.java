package com.edudrive.auth.domain.port;

import com.edudrive.auth.domain.model.CodePurpose;
import java.time.Instant;

/**
 * Remettre un code à usage unique par email ou SMS. Adaptateurs de M1 choisis par
 * edudrive.security.code.delivery : log (démo) ou smtp (emails réels, téléphone simulé).
 *
 * <ul>
 *   <li>Appelé après le commit de M1, dans le fil de la requête : rendre la main vite (file
 *       d'attente en mémoire ou @Async).
 *   <li>Ne jamais enregistrer ni journaliser {@code code}, y compris dans l'historique des
 *       notifications ou les tentatives d'envoi.
 *   <li>Ne pas renvoyer après {@code expiresAt}.
 *   <li>Une exception est absorbée par M1 : l'utilisateur pourra demander un nouveau code.
 * </ul>
 */
public interface CodeSender {
  enum Channel {
    EMAIL,
    SMS
  }

  /**
   * destination : email, ou téléphone au format international (+212...). code : null pour une
   * invitation, qui n'a qu'un lien. linkToken : jeton du lien, à protéger comme le code ; null s'il n'y
   * a pas de lien.
   */
  record CodeMessage(
      CodePurpose purpose,
      Channel channel,
      String destination,
      String firstName,
      String code,
      String linkToken,
      Instant expiresAt) {

    /** Chemin du lien dans l'API ; null s'il n'y a pas de lien. */
    public String linkPath() {
      if (linkToken == null) return null;
      return (purpose == CodePurpose.INVITATION
              ? "/api/v1/auth/invitation?token="
              : "/api/v1/auth/activate/link?token=")
          + linkToken;
    }

    /** Le code ne doit pas fuiter par un affichage accidentel. */
    @Override
    public String toString() {
      return "CodeMessage[purpose=" + purpose + ", channel=" + channel + "]";
    }
  }

  void send(CodeMessage message);
}
