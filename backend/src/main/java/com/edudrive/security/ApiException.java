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

  public ApiException(Kind kind, String code, String message) {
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
}
