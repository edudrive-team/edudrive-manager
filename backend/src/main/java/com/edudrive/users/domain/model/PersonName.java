package com.edudrive.users.domain.model;

import java.text.Normalizer;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Prénom ou nom d'une personne : lettres de toute écriture (accents, arabe), séparées au besoin par
 * une espace, un tiret ou une apostrophe. Même règle dans l'application (person_rules.dart).
 */
public record PersonName(String value) {
  public static final int MIN = 2;
  public static final int MAX = 50;

  /** \p{M} : accents et voyelles arabes écrits comme des signes séparés. */
  private static final Pattern FORMAT =
      Pattern.compile("\\p{L}[\\p{L}\\p{M}]*(?:[ '-]\\p{L}[\\p{L}\\p{M}]*)*");

  /** Espaces en trop retirés et apostrophe des claviers de téléphone (’) ramenée à « ' ». */
  public static Optional<PersonName> parse(String raw) {
    if (raw == null) return Optional.empty();
    String name =
        Normalizer.normalize(raw, Normalizer.Form.NFC)
            .replace('\u2019', '\'')
            .replaceAll("[\\s\\u00A0]+", " ")
            .strip();
    int length = name.codePointCount(0, name.length());
    return length >= MIN && length <= MAX && FORMAT.matcher(name).matches()
        ? Optional.of(new PersonName(name))
        : Optional.empty();
  }
}
