package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.ReminderCase;
import com.edudrive.administration.domain.model.ReminderKind;
import com.edudrive.administration.domain.model.ReminderNeed;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Suivi des relances. Les écritures rejoignent la transaction de l'appelant. */
public interface ReminderLog {
  /** Élèves en formation dont le compte est actif. */
  Set<UUID> activeStudents();

  /** Situation ouverte correspondante, créée au besoin, verrouillée jusqu'à la fin de la transaction. */
  ReminderCase open(ReminderNeed need, LocalDate today);

  /** Faux si cette étape a déjà été enregistrée. */
  boolean record(UUID caseId, int step, ReminderCase.Channel channel);

  /** Clôt les situations de ces sortes qui ne figurent plus dans needs. */
  void closeResolved(Set<ReminderKind> kinds, List<ReminderNeed> needs, LocalDate today);
}
