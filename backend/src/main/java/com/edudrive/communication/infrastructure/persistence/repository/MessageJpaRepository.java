package com.edudrive.communication.infrastructure.persistence.repository;
import com.edudrive.communication.infrastructure.persistence.entity.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.Optional;import java.util.UUID;
/**
 * Spring Data repository for persistence queries used by the communication module.
 */
public interface MessageJpaRepository extends JpaRepository<MessageEntity,UUID>{
    Optional<MessageEntity> findByIdempotencyKey(String key);
    List<MessageEntity> findTop200ByContextTypeAndContextIdOrderByCreatedAtAsc(String contextType,UUID contextId);
}
