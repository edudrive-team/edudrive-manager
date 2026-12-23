package com.edudrive.booking.infrastructure.persistence.repository;

import com.edudrive.booking.infrastructure.persistence.entity.ChangeRequestEntity;
import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface SpringDataChangeRequestRepository
    extends JpaRepository<ChangeRequestEntity, UUID> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from ChangeRequestEntity e where e.id=:id")
  Optional<ChangeRequestEntity> findForUpdate(@Param("id") UUID id);

  List<ChangeRequestEntity> findByStatus(
      com.edudrive.booking.domain.model.ChangeRequest.Status status);
}
