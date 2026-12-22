package com.edudrive.administration.web.dto;

import com.edudrive.administration.domain.model.AuditQuery;
import com.edudrive.administration.domain.model.AuditRecord;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Vues du journal d'audit, séparées de l'entité. */
public final class AuditDtos {
  private AuditDtos() {}

  public record ActorView(UUID id, String name, String email, String role) {
    static ActorView of(AuditRecord.Actor a) {
      if (a == null) return null;
      // Compte supprimé : on garde l'identifiant de la trace, sans nom.
      String name = a.firstName() == null ? null : (a.firstName() + " " + a.lastName()).trim();
      return new ActorView(a.id(), name, a.email(), a.role());
    }
  }

  public record AuditView(
      UUID id,
      Instant occurredAt,
      ActorView actor,
      String actorIp,
      String module,
      String action,
      String entityType,
      String entityId,
      JsonNode oldValues,
      JsonNode newValues) {
    public static AuditView of(AuditRecord r, ObjectMapper json) {
      return new AuditView(
          r.id(), r.occurredAt(), ActorView.of(r.actor()), r.actorIp(), r.module(), r.action(),
          r.entityType(), r.entityId(), parse(json, r.oldValuesJson()), parse(json, r.newValuesJson()));
    }

    private static JsonNode parse(ObjectMapper json, String raw) {
      if (raw == null) return null;
      try {
        return json.readTree(raw);
      } catch (JsonProcessingException e) {
        throw new IllegalStateException("JSON d'audit illisible", e);
      }
    }
  }

  public record AuditPageView(List<AuditView> items, long total, int page, int size) {}

  public record FacetsView(List<String> modules, List<String> actions, List<String> entityTypes) {
    public static FacetsView of(AuditQuery.Facets f) {
      return new FacetsView(f.modules(), f.actions(), f.entityTypes());
    }
  }
}
