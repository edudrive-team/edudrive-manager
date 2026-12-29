package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.infrastructure.persistence.entity.ReminderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Accès atomique aux rappels PostgreSQL. */
public interface ReminderJpaRepository extends JpaRepository<ReminderEntity, UUID> {
    // Verrou transactionnel partagé par toutes les instances pour une même leçon.
    @Query(value="select 1 from pg_advisory_xact_lock(:key)", nativeQuery=true)
    Integer lockLesson(@Param("key") long key);
    @Query("select max(r.generation) from ReminderEntity r where r.lessonId = :lesson")
    Long latestGeneration(@Param("lesson") UUID lesson);
    List<ReminderEntity> findByLessonIdAndStatus(UUID lessonId, String status);
    @Modifying
    @Query(value="""
        insert into lesson_reminder (id,lesson_id,recipient_id,lesson_starts_at,offset_hours,generation,scheduled_at,status)
        values (:id,:lesson,:recipient,:start,:hours,:generation,:scheduled,'PENDING')
        on conflict (lesson_id,recipient_id,offset_hours,generation) do nothing
        """, nativeQuery=true)
    int insertIfAbsent(@Param("id") UUID id, @Param("lesson") UUID lesson,
        @Param("recipient") UUID recipient, @Param("start") Instant start, @Param("hours") int hours,
        @Param("generation") long generation, @Param("scheduled") Instant scheduled);
    @Query(value="select * from lesson_reminder where status='PENDING' and scheduled_at <= :now order by scheduled_at limit 100 for update skip locked",nativeQuery=true)
    List<ReminderEntity> findDue(@Param("now") Instant now);
}
