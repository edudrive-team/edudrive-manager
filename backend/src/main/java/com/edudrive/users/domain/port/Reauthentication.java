package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.UserAccount;

/**
 * Redemande à l'utilisateur connecté de prouver son identité avant une action sensible, fourni par le
 * module d'authentification. À appeler hors transaction : un essai refusé doit rester compté.
 */
public interface Reauthentication {
  /** Mot de passe actuel, ou jeton Google récent pour un compte sans mot de passe. */
  record Proof(String password, String googleIdToken) {
    public static final Proof NONE = new Proof(null, null);

    /** Aucun secret dans un journal. */
    @Override
    public String toString() {
      return "Proof[***]";
    }
  }

  /** Échoue avec une ApiException si la preuve manque ou est refusée. */
  void require(UserAccount account, Proof proof);
}
