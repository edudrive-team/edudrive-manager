package com.edudrive.auth.infrastructure.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.edudrive.auth.domain.model.OAuthIdentity;
import com.edudrive.auth.domain.model.OAuthProvider;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Vraie vérification de signature, avec des clés servies par un faux serveur JWKS local. */
class GoogleTokenVerifierTests {
  private static final String CLIENT_ID = "web-client.apps.googleusercontent.com";

  private static RSAKey key;
  private static HttpServer server;
  private static String jwksUri;
  private static GoogleTokenVerifier verifier;

  @BeforeAll
  static void start() throws Exception {
    key = new RSAKeyGenerator(2048).keyID("k1").generate();
    byte[] body = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/certs",
        exchange -> {
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
    jwksUri = "http://127.0.0.1:" + server.getAddress().getPort() + "/certs";
    verifier = new GoogleTokenVerifier(CLIENT_ID, jwksUri);
  }

  @AfterAll
  static void stop() {
    server.stop(0);
  }

  private static JWTClaimsSet claims(Consumer<JWTClaimsSet.Builder> change) {
    var claims =
        new JWTClaimsSet.Builder()
            .issuer("https://accounts.google.com")
            .audience(CLIENT_ID)
            .subject("google-1")
            .issueTime(Date.from(Instant.now()))
            .expirationTime(Date.from(Instant.now().plusSeconds(3600)))
            .claim("email", "salma@gmail.com")
            .claim("email_verified", true)
            .claim("given_name", "Salma")
            .claim("family_name", "Berrada");
    change.accept(claims);
    return claims.build();
  }

  private static String signed(RSAKey with, Consumer<JWTClaimsSet.Builder> change) throws Exception {
    var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(), claims(change));
    jwt.sign(new RSASSASigner(with));
    return jwt.serialize();
  }

  private static String token(Consumer<JWTClaimsSet.Builder> change) throws Exception {
    return signed(key, change);
  }

  @ParameterizedTest
  @ValueSource(strings = {"https://accounts.google.com", "accounts.google.com"})
  void validTokenGivesTheIdentity(String issuer) throws Exception {
    Instant issued = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(30);
    assertThat(verifier.verify(token(c -> c.issuer(issuer).issueTime(Date.from(issued)))))
        .contains(
            new OAuthIdentity(
                OAuthProvider.GOOGLE, "google-1", "salma@gmail.com", true, "Salma", "Berrada", issued));
  }

  /** auth_time, s'il est fourni, l'emporte : un jeton neuf peut venir d'une connexion ancienne. */
  @Test
  void loginTimeIsPreferredToTheIssueTime() throws Exception {
    Instant login = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(7200);
    assertThat(verifier.verify(token(c -> c.claim("auth_time", login.getEpochSecond()))).orElseThrow().authenticatedAt())
        .isEqualTo(login);
  }

  @Test
  void wrongAudienceIsRefused() throws Exception {
    assertThat(verifier.verify(token(c -> c.audience("autre-application")))).isEmpty();
    assertThat(verifier.verify(token(c -> c.audience((String) null)))).isEmpty();
  }

  @Test
  void wrongIssuerIsRefused() throws Exception {
    assertThat(verifier.verify(token(c -> c.issuer("https://accounts.google.com.pirate.test")))).isEmpty();
    assertThat(verifier.verify(token(c -> c.issuer(null)))).isEmpty();
  }

  @Test
  void expiredTokenOrTokenWithoutExpiryIsRefused() throws Exception {
    var past = Date.from(Instant.now().minusSeconds(600));
    assertThat(verifier.verify(token(c -> c.expirationTime(past)))).isEmpty();
    assertThat(verifier.verify(token(c -> c.expirationTime(null)))).isEmpty();
  }

  @Test
  void signatureMustComeFromGoogleKeys() throws Exception {
    RSAKey other = new RSAKeyGenerator(2048).keyID("k1").generate();
    assertThat(verifier.verify(signed(other, c -> {}))).isEmpty();
    assertThat(verifier.verify(new PlainJWT(claims(c -> {})).serialize())).isEmpty();
    // Clé publique utilisée comme secret HMAC : l'algorithme n'est pas choisi par le jeton.
    var hmac = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("k1").build(), claims(c -> {}));
    hmac.sign(new MACSigner(key.toRSAPublicKey().getEncoded()));
    assertThat(verifier.verify(hmac.serialize())).isEmpty();
    assertThat(verifier.verify("pas-un-jeton")).isEmpty();
  }

  @Test
  void unverifiedEmailIsReported() throws Exception {
    assertThat(verifier.verify(token(c -> c.claim("email_verified", false))).orElseThrow().emailVerified())
        .isFalse();
    assertThat(verifier.verify(token(c -> c.claim("email_verified", null))).orElseThrow().emailVerified())
        .isFalse();
    assertThat(verifier.verify(token(c -> c.claim("email_verified", "true"))).orElseThrow().emailVerified())
        .isTrue();
  }

  @Test
  void missingClientIdOrUnreachableGoogleIsNotARefusal() throws Exception {
    String valid = token(c -> {});
    assertThatThrownBy(() -> new GoogleTokenVerifier("", jwksUri).verify(valid))
        .hasFieldOrPropertyWithValue("code", "OAUTH_NOT_CONFIGURED");
    String nowhere = jwksUri.replace("/certs", "/absent");
    assertThatThrownBy(() -> new GoogleTokenVerifier(CLIENT_ID, nowhere).verify(valid))
        .hasFieldOrPropertyWithValue("code", "OAUTH_UNAVAILABLE");
  }
}
