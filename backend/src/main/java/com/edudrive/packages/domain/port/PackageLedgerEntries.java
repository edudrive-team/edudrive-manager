package com.edudrive.packages.domain.port;

import com.edudrive.packages.domain.model.LedgerEntry;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PackageLedgerEntries {
  void append(LedgerEntry entry);

  Optional<LedgerEntry> findByCommand(UUID commandId);

  /** Retenue de la leçon, s'il y en a une. */
  Optional<LedgerEntry> findHold(UUID lessonId);

  /** Libération ou règlement de la leçon, s'il y en a un. */
  Optional<LedgerEntry> findClosure(UUID lessonId);

  /** Du plus récent au plus ancien. */
  List<LedgerEntry> ofPackage(UUID studentPackageId, int limit);
}
