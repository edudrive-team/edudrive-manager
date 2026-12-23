package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.AuditQuery;
import com.edudrive.administration.domain.model.AuditRecord;
import java.util.Optional;
import java.util.UUID;

/**
 * Lecture seule du journal d'audit. Volontairement sans méthode de modification ni de suppression :
 * seul AuditTrail écrit, et uniquement par ajout.
 */
public interface AuditLog {
  AuditQuery.Page search(AuditQuery query);

  Optional<AuditRecord> find(UUID id);

  AuditQuery.Facets facets();

  /** Date de la dernière trace de cette action sur cette entité, si elle existe. */
  Optional<java.time.Instant> lastOccurrence(String action, String entityId);
}
