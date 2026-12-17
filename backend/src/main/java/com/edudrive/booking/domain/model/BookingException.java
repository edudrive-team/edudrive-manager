package com.edudrive.booking.domain.model;

/** Erreur métier indépendante de HTTP et de Spring. */
public class BookingException extends RuntimeException {
  public enum Kind {
    INVALID,
    NOT_FOUND,
    CONFLICT,
    FORBIDDEN,
    UNAUTHENTICATED,
    UNAVAILABLE,
    INSUFFICIENT_BALANCE
  }

  private final Kind kind;
  private final String code;

  public BookingException(Kind kind, String code, String message) {
    super(message);
    this.kind = kind;
    this.code = code;
  }

  public Kind getKind() {
    return kind;
  }

  public String getCode() {
    return code;
  }

  public static BookingException invalid(String m) {
    return new BookingException(Kind.INVALID, "INVALID_REQUEST", m);
  }

  public static BookingException conflict(String c, String m) {
    return new BookingException(Kind.CONFLICT, c, m);
  }

  public static BookingException missing(String label) {
    return new BookingException(Kind.NOT_FOUND, "NOT_FOUND", label + " introuvable.");
  }

  public static BookingException unavailable(String p) {
    return new BookingException(
        Kind.UNAVAILABLE, "PROVIDER_UNAVAILABLE", "Fournisseur non intégré : " + p);
  }
}
