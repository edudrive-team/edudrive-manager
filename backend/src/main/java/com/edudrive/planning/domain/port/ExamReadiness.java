package com.edudrive.planning.domain.port;

import java.time.LocalDate;
import java.util.UUID;

/** Contrat fourni par M3 : M2 ne calcule ni score pédagogique ni résultat d'examen. */
public interface ExamReadiness {
  record Assessment(boolean ready, LocalDate upcomingExamDate) {}

  Assessment assess(UUID studentId, String licenseCategory);
}
