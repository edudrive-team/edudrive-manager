package com.edudrive.security;

import com.edudrive.users.domain.model.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/** Fabrique et vérifie les jetons d'accès. Le refresh token, lui, sera opaque et stocké haché. */
@Service
public class JwtService {
  private static final String ISSUER = "edudrive-manager";
  private static final String ROLE = "role";

  private final JwtProperties properties;
  private final Clock clock;
  private final SecretKey key;
  private final JwtParser parser;

  public JwtService(JwtProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
    this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    this.parser =
        Jwts.parser()
            .verifyWith(key)
            .requireIssuer(ISSUER)
            .clock(() -> Date.from(clock.instant()))
            .build();
  }

  public String createAccessToken(AuthenticatedUser user) {
    Instant now = clock.instant();
    return Jwts.builder()
        .issuer(ISSUER)
        .subject(user.getName())
        .claim(ROLE, user.role().name())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(properties.accessTokenTtl())))
        .signWith(key, Jwts.SIG.HS256)
        .compact();
  }

  /**
   * Échéance d'un jeton valide émis pour actor ; vide si le jeton n'est pas valide ou appartient à
   * un autre utilisateur.
   */
  public Optional<Instant> verifiedExpiry(String token, UUID actor) {
    try {
      Claims claims = parser.parseSignedClaims(token).getPayload();
      if (!actor.toString().equals(claims.getSubject()) || claims.getExpiration() == null)
        return Optional.empty();
      return Optional.of(claims.getExpiration().toInstant());
    } catch (JwtException | IllegalArgumentException invalid) {
      return Optional.empty();
    }
  }

  /** Vide si le jeton est falsifié, expiré, mal formé ou incomplet : jamais d'accord partiel. */
  public Optional<AuthenticatedUser> authenticate(String token) {
    try {
      Claims claims = parser.parseSignedClaims(token).getPayload();
      String subject = claims.getSubject();
      String role = claims.get(ROLE, String.class);
      if (subject == null || role == null) return Optional.empty();
      return Optional.of(new AuthenticatedUser(UUID.fromString(subject), UserRole.valueOf(role)));
    } catch (JwtException | IllegalArgumentException invalid) {
      return Optional.empty();
    }
  }
}
