package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.UserAccount;
import java.util.UUID;

/**
 * Invitations et codes de confirmation, fournis par le module d'authentification. À appeler dans une
 * transaction, compte verrouillé ; les messages partent après le commit.
 */
public interface AccountVerification {
  /** 503 si aucun envoi n'est configuré. */
  void requireAvailable();

  /**
   * Envoie un lien pour choisir son mot de passe ; il remplace les liens et codes d'activation
   * précédents. Faux si le plafond quotidien est atteint ou, sauf newDestination, si un envoi est trop
   * récent.
   */
  boolean invite(UserAccount account, boolean newDestination);

  /** Envoie un code à newValue, pas au contact actuel. Mêmes limites que {@link #invite}. */
  boolean sendCode(UserAccount account, Type type, String newValue, boolean newDestination);

  /** Vérifie et consomme le code ; un échec compte pour un essai. */
  boolean checkCode(UUID userId, Type type, String code);

  void closeCode(UUID userId, Type type);

  /**
   * Un contact confirmé vient d'être remplacé ou retiré : les codes envoyés à l'ancien ne servent plus,
   * et l'ancien email est prévenu.
   */
  void contactReplaced(UserAccount before, Type type);
}
