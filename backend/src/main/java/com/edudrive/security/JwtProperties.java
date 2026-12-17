package com.edudrive.security;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Réglages JWT : l'application refuse de démarrer si le secret fait moins de 32 caractères. */
@Validated
@ConfigurationProperties("edudrive.security.jwt")
public record JwtProperties(
    @NotNull @Size(min = 32) String secret,
    @NotNull Duration accessTokenTtl,
    @NotNull Duration refreshTokenTtl) {

  /** Le secret ne doit jamais apparaître dans un journal. */
  @Override
  public String toString() {
    return "JwtProperties[accessTokenTtl=" + accessTokenTtl
        + ", refreshTokenTtl=" + refreshTokenTtl + "]";
  }
}
