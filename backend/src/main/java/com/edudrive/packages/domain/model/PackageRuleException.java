package com.edudrive.packages.domain.model;

/** Règle métier des forfaits refusée ; indépendante de HTTP. */
public class PackageRuleException extends RuntimeException {
  private final String code;

  public PackageRuleException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
