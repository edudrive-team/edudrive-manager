package com.edudrive.security;

/** Refus métier des modules M1, traduit en réponse HTTP par ApiExceptionHandler. */
public class ApiException extends RuntimeException {
  public enum Kind {
    INVALID,
    UNAUTHENTICATED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    TOO_MANY_REQUESTS,
    UNAVAILABLE
  }

  private final Kind kind;
  private final String code;
  private final String field;

  public ApiException(Kind kind, String code, String message) {
    this(kind, code, message, null);
  }

  /** field : champ de la requête à corriger, pour afficher le refus au bon endroit. */
  public ApiException(Kind kind, String code, String message, String field) {
    super(message);
    this.kind = kind;
    this.code = code;
    this.field = field;
  }

  public String getField() {
    return field;
  }

  public Kind getKind() {
    return kind;
  }

  public String getCode() {
    return code;
  }
}
