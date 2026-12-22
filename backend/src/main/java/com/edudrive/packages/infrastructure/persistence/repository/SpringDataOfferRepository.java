package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.domain.model.PackageStatus;
import com.edudrive.packages.infrastructure.persistence.entity.*;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.*;

public interface SpringDataOfferRepository extends JpaRepository<PackageOfferEntity, UUID> {
  List<PackageOfferEntity> findByActiveTrueOrderByLicenseCategoryAscNameAsc();

  List<PackageOfferEntity> findAllByOrderByLicenseCategoryAscNameAsc();
}
