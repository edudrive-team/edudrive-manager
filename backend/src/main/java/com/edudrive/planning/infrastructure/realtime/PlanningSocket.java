package com.edudrive.planning.infrastructure.realtime;

import com.edudrive.booking.application.service.IntegrationGateway;
import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.StudentAccess.Permission;
import com.edudrive.booking.web.ActorResolver;
import com.edudrive.planning.domain.model.AdvancedPlanning.Event;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.*;
import org.springframework.http.server.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.*;
import org.springframework.web.socket.server.HandshakeInterceptor;

/** Signal privé de rafraîchissement. La lecture détaillée passe toujours par une API autorisée. */
@Component
public class PlanningSocket extends TextWebSocketHandler implements HandshakeInterceptor {
  private final ActorResolver actors;
  private final IntegrationGateway integrations;
  private final ObjectMapper json;
  private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

  public PlanningSocket(ActorResolver a, IntegrationGateway i, ObjectMapper j) {
    actors = a;
    integrations = i;
    json = j;
  }

  public boolean beforeHandshake(
      ServerHttpRequest request,
      ServerHttpResponse response,
      WebSocketHandler handler,
      Map<String, Object> attributes) {
    if (request.getURI().getRawQuery() != null) {
      response.setStatusCode(HttpStatus.BAD_REQUEST);
      return false;
    }
    try {
      var actor = actors.require(request.getPrincipal());
      integrations.permit(actor, Permission.VIEW_TYPES, null, null);
      attributes.put("actor", actor);
      return true;
    } catch (BookingException error) {
      response.setStatusCode(
          switch (error.getKind()) {
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            default -> HttpStatus.FORBIDDEN;
          });
      return false;
    }
  }

  public void afterHandshake(
      ServerHttpRequest request,
      ServerHttpResponse response,
      WebSocketHandler handler,
      Exception error) {}

  @Override
  public synchronized void afterConnectionEstablished(WebSocketSession session) throws IOException {
    if (sessions.size() >= 200
        || sessions.values().stream()
                .filter(
                    s ->
                        Objects.equals(
                            s.getAttributes().get("actor"), session.getAttributes().get("actor")))
                .count()
            >= 5) {
      session.close(CloseStatus.POLICY_VIOLATION);
      return;
    }
    sessions.put(session.getId(), new ConcurrentWebSocketSessionDecorator(session, 1000, 65536));
  }

  @Override
  public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
    sessions.remove(session.getId());
  }

  @Override
  protected void handleTextMessage(WebSocketSession session, TextMessage message)
      throws IOException {
    session.close(CloseStatus.POLICY_VIOLATION.withReason("Canal de lecture uniquement"));
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void committed(Event event) {
    for (var session : sessions.values()) {
      try {
        UUID actor;
        try {
          actor = actors.require(session.getPrincipal());
          integrations.permit(actor, Permission.VIEW_TYPES, null, null);
        } catch (BookingException error) {
          close(session);
          continue;
        }
        try {
          integrations.permit(
              actor,
              event.studentId() == null && event.instructorId() == null
                  ? Permission.VIEW_GLOBAL_CALENDAR
                  : Permission.VIEW_CALENDAR,
              event.studentId(),
              event.instructorId());
        } catch (BookingException error) {
          if (error.getKind() == BookingException.Kind.FORBIDDEN) continue;
          close(session);
          continue;
        }
        // Les identifiants de l'élève et du moniteur ne figurent pas dans le message envoyé.
        session.sendMessage(
            new TextMessage(
                json.writeValueAsString(
                    Map.of(
                        "eventId",
                        event.id(),
                        "entityId",
                        event.entityId(),
                        "type",
                        event.type(),
                        "version",
                        event.version(),
                        "occurredAt",
                        event.occurredAt()))));
      } catch (Exception error) {
        close(session);
      }
    }
  }

  private void close(WebSocketSession session) {
    sessions.remove(session.getId());
    try {
      session.close(CloseStatus.POLICY_VIOLATION);
    } catch (IOException ignored) {
      /* La connexion est déjà fermée. */
    }
  }
}
