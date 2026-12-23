package com.edudrive.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.users.domain.model.UserRole;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTests {
  private static final String SECRET = "test-secret-0123456789-0123456789-abcdef";
  private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");

  private final AuthenticatedUser user =
      new AuthenticatedUser(UUID.randomUUID(), UserRole.INSTRUCTOR);

  private static JwtService at(Instant instant, String secret) {
    return new JwtService(
        new JwtProperties(secret, Duration.ofMinutes(15), Duration.ofDays(7)),
        Clock.fixed(instant, ZoneOffset.UTC));
  }

  @Test
  void roundTripKeepsIdentityAndRole() {
    var jwt = at(NOW, SECRET);
    assertThat(jwt.authenticate(jwt.createAccessToken(user))).contains(user);
    assertThat(user.getName()).isEqualTo(user.id().toString());
  }

  @Test
  void expiresAfterFifteenMinutes() {
    String token = at(NOW, SECRET).createAccessToken(user);
    assertThat(at(NOW.plusSeconds(14 * 60), SECRET).authenticate(token)).contains(user);
    assertThat(at(NOW.plusSeconds(16 * 60), SECRET).authenticate(token)).isEmpty();
  }

  @Test
  void rejectsTokenSignedWithAnotherSecret() {
    String forged = at(NOW, "another-secret-0123456789-0123456789-xyz").createAccessToken(user);
    assertThat(at(NOW, SECRET).authenticate(forged)).isEmpty();
  }

  @Test
  void rejectsUnsignedTokenAndGarbage() {
    String unsigned =
        Jwts.builder()
            .issuer("edudrive-manager")
            .subject(user.getName())
            .claim("role", "ADMIN")
            .compact();
    var jwt = at(NOW, SECRET);
    assertThat(jwt.authenticate(unsigned)).isEmpty();
    assertThat(jwt.authenticate("n'importe quoi")).isEmpty();
    assertThat(jwt.authenticate("")).isEmpty();
  }

  @Test
  void rejectsSignedTokenWithoutRoleOrSubject() {
    var key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    var jwt = at(NOW, SECRET);
    assertThat(
            jwt.authenticate(
                Jwts.builder()
                    .issuer("edudrive-manager")
                    .subject(user.getName())
                    .signWith(key)
                    .compact()))
        .isEmpty();
    assertThat(
            jwt.authenticate(
                Jwts.builder()
                    .issuer("edudrive-manager")
                    .claim("role", "ADMIN")
                    .signWith(key)
                    .compact()))
        .isEmpty();
  }

  @Test
  void propertiesNeverPrintTheSecret() {
    assertThat(new JwtProperties(SECRET, Duration.ofMinutes(15), Duration.ofDays(7)).toString())
        .doesNotContain(SECRET);
  }
}
