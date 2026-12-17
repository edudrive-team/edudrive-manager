package com.edudrive.booking.domain.port;

import java.util.UUID;

/** M1 doit participer à la même transaction PostgreSQL et rendre chaque opération idempotente. */
public interface PackageLedger {
  int availableMinutes(UUID student);

  void hold(UUID lesson, UUID student, int minutes, UUID command, boolean authorizedOverdraft);

  void release(UUID lesson, UUID student, UUID command);

  void settle(
      UUID lesson, UUID student, int billedMinutes, UUID command, boolean authorizedOverdraft);
}
