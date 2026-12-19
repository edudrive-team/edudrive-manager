package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.AuditEntry;

/** Journal d'audit de M1. L'écriture rejoint la transaction en cours : action et trace vont ensemble. */
public interface AuditTrail {
  void record(AuditEntry entry);
}
