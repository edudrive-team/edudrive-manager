package com.edudrive.communication.infrastructure.persistence.repository;
import com.edudrive.communication.infrastructure.persistence.entity.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
/** Accès à la persistance des messages des conversations pour le module M4. */
public interface MessageJpaRepository extends JpaRepository<MessageEntity,UUID>{
    Optional<MessageEntity> findByIdempotencyKey(String key);
    Optional<MessageEntity> findByIdAndRecipientId(UUID id, UUID recipientId);
    @Query("""
        select m from MessageEntity m where m.contextType = :type and m.contextId = :context
        and (m.senderId = :user or m.recipientId = :user) order by m.createdAt asc
        """)
    List<MessageEntity> conversation(@Param("type") String type, @Param("context") UUID context,
        @Param("user") UUID user, Pageable page);
}
