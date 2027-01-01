package com.edudrive.auth.infrastructure.oauth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** clientId : identifiant OAuth de type « Application Web ». Vide : connexion Google désactivée. */
@ConfigurationProperties("edudrive.security.oauth.google")
public record GoogleOAuthProperties(@DefaultValue("") String clientId) {
  public GoogleOAuthProperties {
    clientId = clientId.strip();
  }
}
