package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.infrastructure.persistence.entity.DeliveryAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the notifications module.
 */
public interface DeliveryAttemptJpaRepository extends JpaRepository<DeliveryAttemptEntity,UUID>{
    boolean existsByNotification_IdAndChannel(UUID notificationId, com.edudrive.notifications.domain.model.NotificationChannel channel);
    @Query(value="select * from notification_delivery_attempt where status='PENDING' and next_attempt_at <= :now order by next_attempt_at limit 100 for update skip locked",nativeQuery=true)
    List<DeliveryAttemptEntity> findDue(@Param("now") Instant now);
}
