package com.edudrive.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Clé de chiffrement des secrets TOTP, distincte du secret JWT. */
@Validated
@ConfigurationProperties("edudrive.security.totp")
public record TotpProperties(
    @NotBlank @Size(min = 32) String encryptionKey,
    @DefaultValue("EduDrive Manager") String issuer) {

  @Override
  public String toString() {
    return "TotpProperties[encryptionKey=***, issuer=" + issuer + "]";
  }
}
