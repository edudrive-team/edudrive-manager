package com.edudrive.administration.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Filtres du journal ; un filtre null est ignoré. from inclus, to exclu. */
public record AuditQuery(
    Instant from,
    Instant to,
    UUID actorId,
    String module,
    String action,
    String entityType,
    String entityId,
    int page,
    int size) {

  public record Page(List<AuditRecord> items, long total, int page, int size) {}

  /** Valeurs présentes dans le journal, pour les listes de filtres de l'écran admin. */
  public record Facets(List<String> modules, List<String> actions, List<String> entityTypes) {}
}
