package com.edudrive.users.domain.port;

import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.model.ContactState;
import java.time.Instant;
import java.util.UUID;

/** Contacts en attente de confirmation et invitations. Écritures dans la transaction de l'appelant. */
public interface PendingContacts {
  /** NONE si le compte n'existe pas. */
  ContactState of(UUID userId);

  /** Remplace la valeur en attente du même type. */
  void request(UUID userId, Type type, String newValue, Instant at);

  void remove(UUID userId, Type type);

  void invited(UUID userId, Instant at);
}
