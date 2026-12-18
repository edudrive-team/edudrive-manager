package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the notifications module.
 */
public interface NotificationJpaRepository extends JpaRepository<NotificationEntity,UUID>{
    Optional<NotificationEntity> findByIdempotencyKey(String key);
    List<NotificationEntity> findTop100ByRecipientIdOrderByCreatedAtDesc(UUID recipientId);
}
