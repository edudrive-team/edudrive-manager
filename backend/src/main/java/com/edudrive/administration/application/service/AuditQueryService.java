package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.AuditQuery;
import com.edudrive.administration.domain.model.AuditRecord;
import com.edudrive.administration.domain.port.AuditLog;
import com.edudrive.security.ApiException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Consultation du journal d'audit par l'administrateur (cahier §3.4.1). */
@Service
public class AuditQueryService {
  private final AuditLog log;

  public AuditQueryService(AuditLog log) {
    this.log = log;
  }

  public AuditQuery.Page search(AuditQuery q) {
    if (q.from() != null && q.to() != null && !q.from().isBefore(q.to()))
      throw new ApiException(
          ApiException.Kind.INVALID, "INVALID_PERIOD", "La date de début doit précéder la date de fin.");
    // Les codes sont enregistrés en majuscules : « login_failed » trouve LOGIN_FAILED.
    return log.search(
        new AuditQuery(
            q.from(), q.to(), q.actorId(), upper(q.module()), upper(q.action()),
            upper(q.entityType()), blankToNull(q.entityId()), q.page(), q.size()));
  }

  public AuditRecord get(UUID id) {
    return log.find(id)
        .orElseThrow(
            () -> new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Trace introuvable."));
  }

  public AuditQuery.Facets facets() {
    return log.facets();
  }

  private static String upper(String value) {
    String v = blankToNull(value);
    return v == null ? null : v.toUpperCase(Locale.ROOT);
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
