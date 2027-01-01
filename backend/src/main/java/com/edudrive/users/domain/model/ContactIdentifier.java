package com.edudrive.users.domain.model;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Email ou téléphone sous une forme unique : « 06 12 34 56 78 » et « +212612345678 » désignent le
 * même compte.
 */
public record ContactIdentifier(Type type, String value) {
  public enum Type {
    EMAIL,
    PHONE
  }

  public static final int MAX_EMAIL = 254;

  /** Tout domaine valide (gmail.com, ensmr.ac.ma…) ; les points ne se suivent pas. */
  private static final Pattern EMAIL =
      Pattern.compile(
          "(?=[^@]{1,64}@)[A-Za-z0-9_%+-]+(?:\\.[A-Za-z0-9_%+-]+)*"
              + "@(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}");

  /** Numéro marocain : 05, 06 ou 07 et 8 chiffres, ou +212 et les 9 mêmes chiffres. */
  private static final Pattern MOROCCAN = Pattern.compile("(?:0|\\+212|00212)([5-7]\\d{8})");

  private static final Pattern OLD_EMAIL = Pattern.compile("[^\\s@]+@[^\\s@.]+(\\.[^\\s@.]+)+");
  private static final Pattern OLD_PHONE = Pattern.compile("\\+\\d{8,15}");

  public static Optional<ContactIdentifier> parse(String raw) {
    if (raw == null) return Optional.empty();
    String value = raw.trim();
    if (value.contains("@"))
      return value.length() <= MAX_EMAIL && EMAIL.matcher(value).matches()
          ? Optional.of(email(value))
          : Optional.empty();
    var phone = MOROCCAN.matcher(digits(value));
    return phone.matches()
        ? Optional.of(new ContactIdentifier(Type.PHONE, "+212" + phone.group(1)))
        : Optional.empty();
  }

  /**
   * Pour retrouver un compte existant (connexion, mot de passe oublié) : accepte aussi les contacts
   * enregistrés avant ces règles, par exemple un numéro étranger. Jamais pour en enregistrer un.
   */
  public static Optional<ContactIdentifier> parseExisting(String raw) {
    return parse(raw).or(() -> parseOld(raw));
  }

  private static Optional<ContactIdentifier> parseOld(String raw) {
    if (raw == null) return Optional.empty();
    String value = raw.trim();
    if (OLD_EMAIL.matcher(value).matches()) return Optional.of(email(value));
    String phone = digits(value);
    if (phone.startsWith("00")) phone = "+" + phone.substring(2);
    return OLD_PHONE.matcher(phone).matches()
        ? Optional.of(new ContactIdentifier(Type.PHONE, phone))
        : Optional.empty();
  }

  private static ContactIdentifier email(String value) {
    return new ContactIdentifier(Type.EMAIL, value.toLowerCase(Locale.ROOT));
  }

  private static String digits(String value) {
    return value.replaceAll("[\\s.()-]", "");
  }

  public String email() {
    return type == Type.EMAIL ? value : null;
  }

  public String phone() {
    return type == Type.PHONE ? value : null;
  }
}
