package com.edudrive.communication.infrastructure.persistence.repository;
import com.edudrive.communication.infrastructure.persistence.entity.FeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;import java.util.List;import java.util.UUID;
/** Accès à la persistance des retours des utilisateurs pour le module M4. */
public interface FeedbackJpaRepository extends JpaRepository<FeedbackEntity,UUID>{List<FeedbackEntity> findTop100ByLessonReferenceOrderByCreatedAtDesc(UUID lessonReference);}
