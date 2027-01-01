package com.edudrive.auth.infrastructure.oauth;

import com.edudrive.auth.domain.model.OAuthIdentity;
import com.edudrive.auth.domain.model.OAuthProvider;
import com.edudrive.auth.domain.port.OAuthTokenVerifier;
import com.edudrive.security.ApiException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Jeton d'identité Google : signature RS256 avec les clés publiques de Google (gardées en cache),
 * émetteur, destinataire et expiration.
 */
@Component
@EnableConfigurationProperties(GoogleOAuthProperties.class)
public class GoogleTokenVerifier implements OAuthTokenVerifier {
  static final String JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";

  /** Google documente les deux formes. */
  private static final Set<String> ISSUERS =
      Set.of("https://accounts.google.com", "accounts.google.com");

  private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

  /** null : aucun client ID configuré. */
  private final JwtDecoder decoder;

  @Autowired
  public GoogleTokenVerifier(GoogleOAuthProperties properties) {
    this(properties.clientId(), JWKS_URI);
  }

  GoogleTokenVerifier(String clientId, String jwksUri) {
    this.decoder = clientId.isBlank() ? null : decoder(clientId, jwksUri);
  }

  private static JwtDecoder decoder(String clientId, String jwksUri) {
    var http = new SimpleClientHttpRequestFactory();
    http.setConnectTimeout(Duration.ofSeconds(5));
    http.setReadTimeout(Duration.ofSeconds(5));
    var decoder =
        NimbusJwtDecoder.withJwkSetUri(jwksUri).restOperations(new RestTemplate(http)).build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(),
            // JwtTimestampValidator accepte un jeton sans expiration.
            new JwtClaimValidator<Object>(JwtClaimNames.EXP, exp -> exp != null),
            new JwtClaimValidator<Object>(
                JwtClaimNames.ISS, iss -> iss != null && ISSUERS.contains(iss.toString())),
            new JwtClaimValidator<List<String>>(
                JwtClaimNames.AUD, aud -> aud != null && aud.contains(clientId))));
    return decoder;
  }

  @Override
  public Optional<OAuthIdentity> verify(String idToken) {
    if (decoder == null)
      throw unavailable("OAUTH_NOT_CONFIGURED", "La connexion avec Google n'est pas activée.");
    Jwt jwt;
    try {
      jwt = decoder.decode(idToken);
    } catch (BadJwtException refused) {
      return Optional.empty();
    } catch (JwtException unreachable) {
      log.warn("Vérification d'un jeton Google impossible : {}", unreachable.getMessage());
      throw unavailable("OAUTH_UNAVAILABLE", "Google ne répond pas : réessayez plus tard.");
    }
    if (jwt.getSubject() == null || jwt.getSubject().isBlank()) return Optional.empty();
    return Optional.of(
        new OAuthIdentity(
            OAuthProvider.GOOGLE,
            jwt.getSubject(),
            jwt.getClaimAsString("email"),
            // Booléen, ou texte « true » selon les jetons.
            "true".equals(jwt.getClaimAsString("email_verified")),
            jwt.getClaimAsString("given_name"),
            jwt.getClaimAsString("family_name"),
            // auth_time n'est pas toujours fourni ; le jeton est émis au moment de la connexion.
            jwt.hasClaim("auth_time") ? jwt.getClaimAsInstant("auth_time") : jwt.getIssuedAt()));
  }

  private static ApiException unavailable(String code, String message) {
    return new ApiException(ApiException.Kind.UNAVAILABLE, code, message);
  }
}
