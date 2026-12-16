package com.edudrive.planning.infrastructure.persistence.repository;

import com.edudrive.planning.infrastructure.persistence.entity.InstructorPeriodEntity;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface SpringDataInstructorPeriodRepository
    extends JpaRepository<InstructorPeriodEntity, UUID> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from InstructorPeriodEntity e where e.id=:id")
  Optional<InstructorPeriodEntity> findForUpdate(@Param("id") UUID id);

  @Query(
      "select p from InstructorPeriodEntity p where p.startTime<:end and p.endTime>:start and"
          + " (:instructor is null or p.instructorId=:instructor) order by p.startTime,p.id")
  List<InstructorPeriodEntity> search(
      @Param("start") OffsetDateTime start,
      @Param("end") OffsetDateTime end,
      @Param("instructor") UUID instructor);
}
