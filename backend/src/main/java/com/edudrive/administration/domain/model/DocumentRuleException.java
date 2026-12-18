package com.edudrive.administration.domain.model;

/** Règle du dossier refusée ; indépendante de HTTP. */
public class DocumentRuleException extends RuntimeException {
  private final String code;

  public DocumentRuleException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
