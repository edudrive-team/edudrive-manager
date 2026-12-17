package com.edudrive.administration.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Trace lue dans le journal, avec l'auteur résolu. Les valeurs avant/après restent du JSON brut :
 * leur forme dépend du module qui a écrit la trace.
 */
public record AuditRecord(
    UUID id,
    Instant occurredAt,
    Actor actor,
    String actorIp,
    String module,
    String action,
    String entityType,
    String entityId,
    String oldValuesJson,
    String newValuesJson) {

  /** Auteur au moment de la lecture ; id seul si le compte a été supprimé, null si système. */
  public record Actor(UUID id, String firstName, String lastName, String email, String role) {}
}
