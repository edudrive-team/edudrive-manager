package com.edudrive.notifications.infrastructure.persistence.repository;

import com.edudrive.notifications.domain.model.NotificationChannel;
import com.edudrive.notifications.infrastructure.persistence.entity.NotificationTypePreference;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès aux préférences de notification par type et par canal. */
public interface NotificationTypePreferences extends JpaRepository<NotificationTypePreference, UUID> {
    Optional<NotificationTypePreference> findByUserIdAndEventTypeAndChannel(UUID user, String type, NotificationChannel channel);
    List<NotificationTypePreference> findAllByUserId(UUID user);
}
