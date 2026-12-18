package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationPreferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the notifications module.
 */
public interface NotificationPreferenceJpaRepository extends JpaRepository<NotificationPreferenceEntity,UUID>{
    Optional<NotificationPreferenceEntity> findByUserIdAndChannel(UUID userId, NotificationChannel channel);
    java.util.List<NotificationPreferenceEntity> findAllByUserId(UUID userId);
}
