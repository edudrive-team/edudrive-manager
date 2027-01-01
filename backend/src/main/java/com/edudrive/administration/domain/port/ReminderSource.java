package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.ReminderKind;
import com.edudrive.administration.domain.model.ReminderNeed;
import com.edudrive.administration.domain.model.SchoolSettings;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Module de M1 qui repère des situations à relancer (forfaits, dossiers). */
public interface ReminderSource {
  /** Sortes de situations dont cette source est seule responsable. */
  Set<ReminderKind> kinds();

  /** Au plus une situation par élève et par sorte. */
  List<ReminderNeed> needs(LocalDate today, SchoolSettings settings, Set<UUID> activeStudents);
}
