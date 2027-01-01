package com.edudrive.auth.infrastructure.oauth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

/** Client ID livré dans application.properties, remplaçable par variable d'environnement. */
class GoogleOAuthPropertiesTests {
  private static String clientId(Map<String, Object> variables) throws Exception {
    var environment = new StandardEnvironment();
    var sources = environment.getPropertySources();
    sources.replace(
        StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
        new SystemEnvironmentPropertySource(
            StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, variables));
    new PropertiesPropertySourceLoader()
        .load("application", new ClassPathResource("application.properties"))
        .forEach(sources::addLast);
    return Binder.get(environment)
        .bind("edudrive.security.oauth.google", GoogleOAuthProperties.class)
        .get()
        .clientId();
  }

  @Test
  void webClientIdIsConfiguredByDefault() throws Exception {
    assertThat(clientId(Map.of())).matches("\\d+-\\w+\\.apps\\.googleusercontent\\.com");
  }

  @Test
  void environmentVariableReplacesIt() throws Exception {
    assertThat(clientId(Map.of("EDUDRIVE_SECURITY_OAUTH_GOOGLE_CLIENT_ID", "autre-projet")))
        .isEqualTo("autre-projet");
  }
}
