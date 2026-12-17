package com.edudrive.packages.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Ligne du registre des heures : chaque mouvement du solde y laisse une trace. minutesDelta est la
 * variation des minutes disponibles, donc la somme des lignes d'un forfait vaut son disponible.
 */
public record LedgerEntry(
    UUID id,
    UUID studentPackageId,
    Type type,
    int minutesDelta,
    UUID lessonId,
    UUID commandId,
    String reason,
    UUID authorId,
    Instant createdAt,
    boolean authorizedOverdraft) {

  /** Mêmes valeurs que la contrainte CHECK de package_ledger_entries.entry_type. */
  public enum Type {
    CREDIT,
    HOLD,
    RELEASE,
    SETTLE,
    ADJUST,
    MOCK_EXAM
  }
}
