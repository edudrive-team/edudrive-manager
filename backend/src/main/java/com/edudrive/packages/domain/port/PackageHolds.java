package com.edudrive.packages.domain.port;

import com.edudrive.packages.domain.model.PackageHold;
import java.util.Optional;
import java.util.UUID;

public interface PackageHolds {
  Optional<PackageHold> find(UUID lessonId);

  /** Échoue si la leçon a déjà une retenue (clé primaire lesson_id). */
  void create(PackageHold hold);

  /** Enregistre la clôture d'une retenue ouverte. */
  void close(PackageHold hold);
}
