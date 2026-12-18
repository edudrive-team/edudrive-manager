package com.edudrive.administration.domain.model;

/** Réglage refusé ; indépendant de HTTP. */
public class SettingsRuleException extends RuntimeException {
  private final String code;

  public SettingsRuleException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String getCode() {
    return code;
  }
}
