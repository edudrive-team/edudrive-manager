package com.edudrive.communication.infrastructure.persistence.repository;
import com.edudrive.communication.infrastructure.persistence.entity.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.Optional;import java.util.UUID;
/** Accès à la persistance des messages des conversations pour le module M4. */
public interface MessageJpaRepository extends JpaRepository<MessageEntity,UUID>{
    Optional<MessageEntity> findByIdempotencyKey(String key);
    List<MessageEntity> findTop200ByContextTypeAndContextIdOrderByCreatedAtAsc(String contextType,UUID contextId);
}
