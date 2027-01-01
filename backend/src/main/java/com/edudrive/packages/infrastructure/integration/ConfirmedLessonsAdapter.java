package com.edudrive.packages.infrastructure.integration;

import com.edudrive.packages.infrastructure.persistence.repository.SpringDataHoldRepository;
import com.edudrive.users.domain.port.ConfirmedLessons;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * M2 demande une retenue (PackageLedger.hold) à chaque confirmation de leçon, et la ligne de
 * package_holds n'est jamais supprimée : M1 répond donc avec ses propres données, sans lire les
 * tables de M2.
 */
@Component
public class ConfirmedLessonsAdapter implements ConfirmedLessons {
  private final SpringDataHoldRepository holds;

  public ConfirmedLessonsAdapter(SpringDataHoldRepository holds) {
    this.holds = holds;
  }

  @Override
  @Transactional(readOnly = true)
  public boolean existFor(UUID studentId) {
    return holds.existsForStudent(studentId);
  }
}
