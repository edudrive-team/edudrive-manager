package com.edudrive.booking.web;

import com.edudrive.booking.application.service.IntegrationGateway;
import com.edudrive.booking.domain.model.BookingException;
import java.security.Principal;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Le principal vient du serveur d'authentification, jamais du JSON ou d'un en-tête actorId. */
@Component
public class ActorResolver {
  private final IntegrationGateway integrations;

  public ActorResolver(IntegrationGateway integrations) {
    this.integrations = integrations;
  }

  public UUID require(Principal principal) {
    var identity = integrations.students();
    if (principal == null)
      throw new BookingException(
          BookingException.Kind.UNAUTHENTICATED,
          "AUTHENTICATION_REQUIRED",
          "Authentification obligatoire.");
    try {
      UUID actor = identity.resolveActor(principal.getName());
      if (actor == null) throw new IllegalArgumentException("Principal inconnu");
      return actor;
    } catch (IllegalArgumentException error) {
      throw new BookingException(
          BookingException.Kind.UNAUTHENTICATED,
          "INVALID_PRINCIPAL",
          "Identité authentifiée non reconnue.");
    }
  }
}
