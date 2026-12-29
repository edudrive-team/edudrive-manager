package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.infrastructure.persistence.entity.NotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Accès à la persistance des notifications des destinataires pour le module M4. */
public interface NotificationJpaRepository extends JpaRepository<NotificationEntity,UUID>{
    Optional<NotificationEntity> findByIdempotencyKey(String key);
    Optional<NotificationEntity> findByIdAndRecipientId(UUID id, UUID recipientId);
    List<NotificationEntity> findTop100ByRecipientIdOrderByCreatedAtDesc(UUID recipientId);
}
