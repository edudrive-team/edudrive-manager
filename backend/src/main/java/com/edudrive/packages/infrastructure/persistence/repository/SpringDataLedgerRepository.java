package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.domain.model.PackageStatus;
import com.edudrive.packages.infrastructure.persistence.entity.*;
import jakarta.persistence.LockModeType;
import com.edudrive.packages.domain.model.LedgerEntry;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.*;

public interface SpringDataLedgerRepository extends JpaRepository<LedgerEntryEntity, UUID> {
  Optional<LedgerEntryEntity> findByCommandId(UUID commandId);

  @Query(
      "select e from LedgerEntryEntity e where e.lessonId = :lessonId and e.type in :types")
  Optional<LedgerEntryEntity> findByLesson(
      UUID lessonId, Collection<LedgerEntry.Type> types);

  List<LedgerEntryEntity> findByStudentPackageIdOrderByCreatedAtDesc(
      UUID studentPackageId, Limit limit);
}
