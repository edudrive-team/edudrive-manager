package com.edudrive.communication.infrastructure.persistence.repository;
import com.edudrive.communication.infrastructure.persistence.entity.FeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.UUID;
/**
 * Spring Data repository for persistence queries used by the communication module.
 */
public interface FeedbackJpaRepository extends JpaRepository<FeedbackEntity,UUID>{List<FeedbackEntity> findTop100ByLessonReferenceOrderByCreatedAtDesc(UUID lessonReference);}
