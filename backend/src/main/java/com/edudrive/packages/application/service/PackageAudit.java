package com.edudrive.packages.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Traces du module forfaits (§3.3.2 : ajustements et prolongations motivés). */
@Component
public class PackageAudit {
  private final AuditTrail trail;

  public PackageAudit(AuditTrail trail) {
    this.trail = trail;
  }

  void record(
      UUID actor, String action, String entityType, UUID entityId, Map<String, Object> before,
      Map<String, Object> after) {
    trail.record(
        new AuditEntry(actor, "PACKAGES", action, entityType, entityId.toString(), before, after));
  }
}
