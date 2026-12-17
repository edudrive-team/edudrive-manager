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

  private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@.]+(\\.[^\\s@.]+)+");
  private static final Pattern PHONE = Pattern.compile("\\+\\d{8,15}");
  private static final Pattern MOROCCAN_LOCAL = Pattern.compile("0[5-7]\\d{8}");

  public static Optional<ContactIdentifier> parse(String raw) {
    if (raw == null) return Optional.empty();
    String value = raw.trim();
    if (value.contains("@")) {
      boolean valid = value.length() <= 255 && EMAIL.matcher(value).matches();
      return valid
          ? Optional.of(new ContactIdentifier(Type.EMAIL, value.toLowerCase(Locale.ROOT)))
          : Optional.empty();
    }
    String phone = value.replaceAll("[\\s.()-]", "");
    if (phone.startsWith("00")) phone = "+" + phone.substring(2);
    else if (MOROCCAN_LOCAL.matcher(phone).matches()) phone = "+212" + phone.substring(1);
    return PHONE.matcher(phone).matches()
        ? Optional.of(new ContactIdentifier(Type.PHONE, phone))
        : Optional.empty();
  }

  public String email() {
    return type == Type.EMAIL ? value : null;
  }

  public String phone() {
    return type == Type.PHONE ? value : null;
  }
}
