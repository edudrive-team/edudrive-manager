package com.edudrive.planning;

import static org.assertj.core.api.Assertions.*;

import com.edudrive.booking.support.*;
import com.edudrive.booking.support.M2TestProviders.*;
import com.edudrive.planning.application.service.PlanningFacts;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.security.Principal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@Import({M2TestProviders.class, TestDatabaseGuard.class, PlanningSocketTests.TestPrincipal.class})
class PlanningSocketTests extends PostgresTestSupport {
  @TestConfiguration(proxyBeanMethods = false)
  static class TestPrincipal {
    // Authentification de test exclusivement : aucun en-tête de ce type en production.
    @Bean
    FilterRegistrationBean<OncePerRequestFilter> principalFilter() {
      var registration = new FilterRegistrationBean<OncePerRequestFilter>();
      registration.setFilter(
          new OncePerRequestFilter() {
            protected void doFilterInternal(
                HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
              String actor = request.getHeader("X-Test-Principal");
              chain.doFilter(
                  new HttpServletRequestWrapper(request) {
                    public Principal getUserPrincipal() {
                      return actor == null ? null : () -> actor;
                    }
                  },
                  response);
            }
          });
      registration.addUrlPatterns("/ws/planning");
      return registration;
    }
  }

  static class Inbox implements WebSocket.Listener {
    final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
    final StringBuilder text = new StringBuilder();
    final CompletableFuture<Integer> closed = new CompletableFuture<>();

    public CompletionStage<?> onClose(WebSocket socket, int status, String reason) {
      closed.complete(status);
      return null;
    }

    public void onOpen(WebSocket socket) {
      socket.request(1);
    }

    public CompletionStage<?> onText(WebSocket socket, CharSequence value, boolean last) {
      text.append(value);
      if (last) {
        messages.add(text.toString());
        text.setLength(0);
      }
      socket.request(1);
      return null;
    }
  }

  @LocalServerPort int port;
  @Autowired com.edudrive.security.JwtService jwt;
  @Autowired Identity identity;
  @Autowired MutableClock clock;
  @Autowired PlanningFacts facts;
  @Autowired PlatformTransactionManager manager;

  @BeforeEach
  void time() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
  }

  WebSocket connect(UUID actor, Inbox inbox) throws Exception {
    return HttpClient.newHttpClient()
        .newWebSocketBuilder()
        .header("X-Test-Principal", actor.toString())
        .header("Authorization", "Bearer " + jwt.createAccessToken(new com.edudrive.security.AuthenticatedUser(actor, com.edudrive.users.domain.model.UserRole.STUDENT)))
        .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/planning"), inbox)
        .get(5, TimeUnit.SECONDS);
  }

  void emit(UUID entity, UUID student) {
    new TransactionTemplate(manager)
        .execute(
            status -> {
              facts.record(entity, "CalendarChanged", 3, student, null);
              return null;
            });
  }

  @Test
  void realWebSocketReceivesOnlyCommittedAuthorizedEvents() throws Exception {
    UUID student = identity.register(Role.STUDENT),
        other = identity.register(Role.STUDENT),
        admin = identity.register(Role.ADMIN),
        entity = UUID.randomUUID();
    var own = new Inbox();
    var peer = new Inbox();
    var staff = new Inbox();
    var a = connect(student, own);
    var b = connect(other, peer);
    var c = connect(admin, staff);
    try {
      emit(entity, student);
      String message = own.messages.poll(3, TimeUnit.SECONDS);
      assertThat(message)
          .contains(entity.toString(), "\"version\":3", "CalendarChanged")
          .doesNotContain(student.toString());
      assertThat(staff.messages.poll(3, TimeUnit.SECONDS)).contains(entity.toString());
      assertThat(peer.messages.poll(200, TimeUnit.MILLISECONDS)).isNull();
    } finally {
      a.abort();
      b.abort();
      c.abort();
    }
  }

  @Test
  void rollbackDoesNotBroadcast() throws Exception {
    UUID student = identity.register(Role.STUDENT);
    var inbox = new Inbox();
    var socket = connect(student, inbox);
    try {
      new TransactionTemplate(manager)
          .execute(
              status -> {
                facts.record(UUID.randomUUID(), "Rollback", 0, student, null);
                status.setRollbackOnly();
                return null;
              });
      assertThat(inbox.messages.poll(300, TimeUnit.MILLISECONDS)).isNull();
    } finally {
      socket.abort();
    }
  }

  @Test
  void uncommittedEventWaitsForCommit() throws Exception {
    UUID student = identity.register(Role.STUDENT);
    var inbox = new Inbox();
    var socket = connect(student, inbox);
    var template = new TransactionTemplate(manager);
    try {
      template.execute(
          status -> {
            facts.record(UUID.randomUUID(), "AfterCommit", 0, student, null);
            assertThat(inbox.messages).isEmpty();
            return null;
          });
      assertThat(inbox.messages.poll(3, TimeUnit.SECONDS)).contains("AfterCommit");
    } finally {
      socket.abort();
    }
  }

  @Test
  void expirationClosesIdleChannelAndAllowsFreshToken() throws Exception {
    UUID student = identity.register(Role.STUDENT);
    var inbox = new Inbox();
    var first = connect(student, inbox);
    try {
      clock.set(clock.instant().plusSeconds(901));
      assertThat(inbox.closed.get(5, TimeUnit.SECONDS)).isEqualTo(4001);
      connect(student, new Inbox()).abort();
    } finally { first.abort(); }
  }

  @Test
  void anonymousHandshakeIsRejected() throws Exception {
    var client = HttpClient.newHttpClient();
    var request =
        client
            .newWebSocketBuilder()
            .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/planning"), new Inbox());
    assertThatThrownBy(() -> request.get(5, TimeUnit.SECONDS))
        .hasCauseInstanceOf(WebSocketHandshakeException.class);
    try {
      request.join();
    } catch (CompletionException e) {
      assertThat(((WebSocketHandshakeException) e.getCause()).getResponse().statusCode())
          .isEqualTo(401);
    }
  }

  @Test
  void foreignOriginIsRejected() throws Exception {
    UUID actor = identity.register(Role.STUDENT);
    var request =
        HttpClient.newHttpClient()
            .newWebSocketBuilder()
            .header("X-Test-Principal", actor.toString())
        .header("Authorization", "Bearer " + jwt.createAccessToken(new com.edudrive.security.AuthenticatedUser(actor, com.edudrive.users.domain.model.UserRole.STUDENT)))
            .header("Origin", "https://foreign.invalid")
            .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws/planning"), new Inbox());
    try {
      request.get(5, TimeUnit.SECONDS);
      fail("Connexion étrangère acceptée");
    } catch (ExecutionException e) {
      assertThat(e.getCause()).isInstanceOf(WebSocketHandshakeException.class);
      assertThat(((WebSocketHandshakeException) e.getCause()).getResponse().statusCode())
          .isEqualTo(403);
    }
  }

  @Test
  void queryTokensAreRejected() throws Exception {
    UUID actor = identity.register(Role.STUDENT);
    var request =
        HttpClient.newHttpClient()
            .newWebSocketBuilder()
            .header("X-Test-Principal", actor.toString())
        .header("Authorization", "Bearer " + jwt.createAccessToken(new com.edudrive.security.AuthenticatedUser(actor, com.edudrive.users.domain.model.UserRole.STUDENT)))
            .buildAsync(
                URI.create("ws://127.0.0.1:" + port + "/ws/planning?token=forbidden"), new Inbox());
    try {
      request.get(5, TimeUnit.SECONDS);
      fail("Jeton URL accepté");
    } catch (ExecutionException e) {
      assertThat(e.getCause()).isInstanceOf(WebSocketHandshakeException.class);
      assertThat(((WebSocketHandshakeException) e.getCause()).getResponse().statusCode())
          .isEqualTo(400);
    }
  }

  @Test
  void revokedIdentityIsDisconnectedBeforeAnotherEvent() throws Exception {
    UUID student = identity.register(Role.STUDENT);
    var inbox = new Inbox();
    var socket = connect(student, inbox);
    try {
      identity.revoke(student);
      emit(UUID.randomUUID(), student);
      assertThat(inbox.closed.get(3, TimeUnit.SECONDS)).isEqualTo(1008);
      assertThat(inbox.messages).isEmpty();
    } finally {
      socket.abort();
    }
  }

  @Test
  void reconnectReceivesFutureChanges() throws Exception {
    UUID student = identity.register(Role.STUDENT);
    var old = new Inbox();
    var first = connect(student, old);
    first.sendClose(WebSocket.NORMAL_CLOSURE, "reconnexion").get(3, TimeUnit.SECONDS);
    old.closed.get(3, TimeUnit.SECONDS);
    var next = new Inbox();
    var socket = connect(student, next);
    UUID id = UUID.randomUUID();
    try {
      emit(id, student);
      assertThat(next.messages.poll(3, TimeUnit.SECONDS)).contains(id.toString());
    } finally {
      socket.abort();
    }
  }
}
