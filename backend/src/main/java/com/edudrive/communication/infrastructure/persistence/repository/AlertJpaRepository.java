package com.edudrive.communication.infrastructure.persistence.repository;
import com.edudrive.communication.infrastructure.persistence.entity.AlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.UUID;
/** Accès à la persistance des alertes de communication pour le module M4. */
public interface AlertJpaRepository extends JpaRepository<AlertEntity,UUID>{
    List<AlertEntity> findTop100ByCreatorIdOrderByCreatedAtDesc(UUID creatorId);
    List<AlertEntity> findTop100ByStatusOrderByCreatedAtDesc(String status);
}
