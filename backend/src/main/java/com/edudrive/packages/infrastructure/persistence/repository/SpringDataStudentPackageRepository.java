package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.domain.model.PackageStatus;
import com.edudrive.packages.infrastructure.persistence.entity.*;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.*;

public interface SpringDataStudentPackageRepository extends JpaRepository<StudentPackageEntity, UUID> {
  Optional<StudentPackageEntity> findByStudentIdAndStatus(UUID studentId, PackageStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from StudentPackageEntity p where p.studentId = :studentId and p.status = :status")
  Optional<StudentPackageEntity> findForUpdate(UUID studentId, PackageStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from StudentPackageEntity p where p.id = :id")
  Optional<StudentPackageEntity> lockById(UUID id);

  List<StudentPackageEntity> findByStudentIdOrderByStartsOnDesc(UUID studentId);
}
