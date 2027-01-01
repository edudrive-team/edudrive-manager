package com.edudrive.auth.support;

import com.edudrive.auth.domain.model.OAuthIdentity;
import com.edudrive.auth.domain.port.OAuthTokenVerifier;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Remplace Google : seuls les jetons déclarés par le test sont acceptés. */
public class FakeOAuthTokenVerifier implements OAuthTokenVerifier {
  public final Map<String, OAuthIdentity> tokens = new ConcurrentHashMap<>();

  @Override
  public Optional<OAuthIdentity> verify(String idToken) {
    return Optional.ofNullable(tokens.get(idToken));
  }

  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {
    @Bean
    @Primary
    FakeOAuthTokenVerifier fakeOAuthTokenVerifier() {
      return new FakeOAuthTokenVerifier();
    }
  }
}
