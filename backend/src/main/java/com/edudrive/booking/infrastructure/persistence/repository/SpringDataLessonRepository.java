package com.edudrive.booking.infrastructure.persistence.repository;

import com.edudrive.booking.infrastructure.persistence.entity.LessonEntity;
import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface SpringDataLessonRepository extends JpaRepository<LessonEntity, UUID> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from LessonEntity e where e.id=:id")
  Optional<LessonEntity> findForUpdate(@Param("id") UUID id);

  @Query(
      """
select l from LessonEntity l where l.startTime<:end and l.endTime>:start
and (:student is null or l.studentId=:student) and (:instructor is null or l.instructorId=:instructor)
and (:vehicle is null or l.vehicleId=:vehicle) order by l.startTime,l.id
""")
  List<LessonEntity> search(
      @Param("start") OffsetDateTime start,
      @Param("end") OffsetDateTime end,
      @Param("student") UUID student,
      @Param("instructor") UUID instructor,
      @Param("vehicle") UUID vehicle);

  @Query(
      "select count(l)>0 from LessonEntity l where"
          + " l.status=com.edudrive.booking.domain.model.LessonStatus.IN_PROGRESS and"
          + " l.id<>:excluded and (l.studentId=:student or l.instructorId=:instructor or"
          + " l.vehicleId=:vehicle)")
  boolean hasRunning(
      @Param("student") UUID student,
      @Param("instructor") UUID instructor,
      @Param("vehicle") UUID vehicle,
      @Param("excluded") UUID excluded);
}
