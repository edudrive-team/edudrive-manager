package com.edudrive.users.domain.model;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Règles du cahier §3.1.1. */
public final class PasswordPolicy {
  /** BCrypt ignore ou refuse ce qui dépasse 72 octets : mieux vaut le dire à l'utilisateur. */
  private static final int BCRYPT_MAX_BYTES = 72;

  private PasswordPolicy() {}

  /** Liste des règles non respectées ; vide si le mot de passe convient. */
  public static List<String> violations(String password) {
    List<String> missing = new ArrayList<>();
    if (password.codePointCount(0, password.length()) < 8) missing.add("8 caractères minimum");
    if (password.codePoints().noneMatch(Character::isUpperCase)) missing.add("une majuscule");
    if (password.codePoints().noneMatch(Character::isDigit)) missing.add("un chiffre");
    if (password.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || Character.isWhitespace(c)))
      missing.add("un caractère spécial");
    if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES)
      missing.add("72 octets maximum");
    return missing;
  }
}
