package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.infrastructure.persistence.entity.PackageHoldEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataHoldRepository extends JpaRepository<PackageHoldEntity, UUID> {
  @Query(
      "select count(h) > 0 from PackageHoldEntity h join StudentPackageEntity p"
          + " on p.id = h.studentPackageId where p.studentId = :studentId")
  boolean existsForStudent(UUID studentId);
}
