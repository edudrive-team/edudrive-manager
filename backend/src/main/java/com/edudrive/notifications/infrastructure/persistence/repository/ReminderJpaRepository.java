package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.infrastructure.persistence.entity.ReminderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the notifications module.
 */
public interface ReminderJpaRepository extends JpaRepository<ReminderEntity,UUID>{
    boolean existsByLessonIdAndGeneration(UUID lessonId,long generation);
    List<ReminderEntity> findByLessonIdAndStatus(UUID lessonId,String status);
    @Query(value="select * from lesson_reminder where status='PENDING' and scheduled_at <= :now order by scheduled_at limit 100 for update skip locked",nativeQuery=true)
    List<ReminderEntity> findDue(@Param("now") Instant now);
}
