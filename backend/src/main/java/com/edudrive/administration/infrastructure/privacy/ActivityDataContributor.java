package com.edudrive.administration.infrastructure.privacy;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * M1 : traces du journal d'audit qui concernent la personne.
 *
 * <p>Export : ses connexions, ses actions et les actions faites sur son compte. L'adresse IP n'est
 * donnée que pour ses propres actions ; les valeurs avant/après ne sont pas reprises.
 *
 * <p>Effacement : le journal est une preuve de sécurité, il est conservé. Seules les valeurs
 * personnelles (nom, email, téléphone, nom de fichier, empreinte de fichier) sont remplacées par
 * « [effacé] » ; action, date, auteur et adresse IP restent. L'opération est elle-même tracée.
 */
@Component
public class ActivityDataContributor implements PersonalDataContributor {
  static final Set<String> PERSONAL_KEYS =
      Set.of("email", "phone", "firstName", "lastName", "identifier", "originalName", "sha256");
  static final String ERASED = "[effacé]";

  private final JdbcTemplate jdbc;
  private final AuditTrail trail;
  private final ObjectMapper json;

  public ActivityDataContributor(JdbcTemplate jdbc, AuditTrail trail, ObjectMapper json) {
    this.jdbc = jdbc;
    this.trail = trail;
    this.json = json;
  }

  @Override
  public String domain() {
    return "ACTIVITY";
  }

  @Override
  public Map<String, Object> export(UUID userId) {
    var rows =
        jdbc.queryForList(
            "select occurred_at, module, action, (actor_id = ?) as by_me,"
                + " case when actor_id = ? then actor_ip end as ip"
                + " from audit_logs where actor_id = ? or entity_id = ? order by occurred_at, seq",
            userId, userId, userId, userId.toString());
    return rows.isEmpty() ? Map.of() : Map.of("events", JdbcRows.clean(rows));
  }

  @Override
  public void erase(UUID userId, UUID requestId) {
    String id = userId.toString();
    // Traces sur la personne, de la personne, ou sur ses pièces (qui portent studentId).
    var rows =
        jdbc.queryForList(
            "select id, old_values::text as old_v, new_values::text as new_v from audit_logs"
                + " where (entity_id = ? or actor_id = ? or new_values->>'studentId' = ?"
                + " or old_values->>'studentId' = ?)"
                + " and (old_values is not null or new_values is not null) for update",
            id, userId, id, id);
    int changed = 0;
    for (var row : rows) {
      String oldV = scrub((String) row.get("old_v"));
      String newV = scrub((String) row.get("new_v"));
      if (same(oldV, row.get("old_v")) && same(newV, row.get("new_v"))) continue;
      jdbc.update(
          "update audit_logs set old_values = cast(? as jsonb), new_values = cast(? as jsonb) where id = ?",
          oldV, newV, row.get("id"));
      changed++;
    }
    trail.record(
        new AuditEntry(null, "ADMINISTRATION", "AUDIT_VALUES_ERASED", "ERASURE_REQUEST", requestId.toString(), null,
            Map.of("userId", id, "entries", changed)));
  }

  private static boolean same(String a, Object b) {
    return a == null ? b == null : a.equals(b);
  }

  /** Remplace les valeurs personnelles, à toute profondeur ; renvoie le texte inchangé sinon. */
  String scrub(String text) {
    if (text == null) return null;
    try {
      JsonNode node = json.readTree(text);
      return scrubNode(node) ? json.writeValueAsString(node) : text;
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Trace d'audit illisible", e);
    }
  }

  private static boolean scrubNode(JsonNode node) {
    boolean changed = false;
    if (node instanceof ObjectNode object) {
      var names = object.fieldNames();
      var keys = new java.util.ArrayList<String>();
      names.forEachRemaining(keys::add);
      for (String key : keys) {
        JsonNode value = object.get(key);
        if (PERSONAL_KEYS.contains(key) && !value.isNull() && !ERASED.equals(value.asText())) {
          object.set(key, TextNode.valueOf(ERASED));
          changed = true;
        } else changed |= scrubNode(value);
      }
    } else if (node.isArray()) {
      for (JsonNode item : node) changed |= scrubNode(item);
    }
    return changed;
  }
}
