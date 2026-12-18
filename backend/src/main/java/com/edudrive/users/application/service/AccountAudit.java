package com.edudrive.users.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Traces des modifications de comptes, avec les seules valeurs changées (avant / après). */
@Component
public class AccountAudit {
  /** Accumule les champs modifiés. */
  public static final class Diff {
    final Map<String, Object> before = new LinkedHashMap<>();
    final Map<String, Object> after = new LinkedHashMap<>();

    public Diff field(String name, Object oldValue, Object newValue) {
      if (!Objects.equals(oldValue, newValue)) {
        before.put(name, oldValue == null ? null : oldValue.toString());
        after.put(name, newValue == null ? null : newValue.toString());
      }
      return this;
    }

    public boolean isEmpty() {
      return after.isEmpty();
    }
  }

  private final AuditTrail trail;

  public AccountAudit(AuditTrail trail) {
    this.trail = trail;
  }

  public void record(UUID actor, String action, UUID userId, Diff diff) {
    trail.record(
        new AuditEntry(
            actor,
            "USERS",
            action,
            "USER",
            userId.toString(),
            // Création : aucune valeur avant, inutile d'enregistrer des champs vides.
            diff.before.values().stream().allMatch(Objects::isNull) ? null : diff.before,
            diff.after.isEmpty() ? null : diff.after));
  }
}
