package com.edudrive.auth.domain.model;

/** Mêmes valeurs que la contrainte CHECK de one_time_codes.purpose. */
public enum CodePurpose {
  ACTIVATION,
  PASSWORD_RESET,
  /** Compte créé par l'école : seul le lien sert, pour choisir son mot de passe. */
  INVITATION,
  /** Envoyés au nouveau contact, jamais à l'actuel. */
  EMAIL_CHANGE,
  PHONE_CHANGE
}
