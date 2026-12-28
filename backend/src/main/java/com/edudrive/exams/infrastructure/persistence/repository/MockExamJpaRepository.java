package com.edudrive.exams.infrastructure.persistence.repository;

import com.edudrive.exams.infrastructure.persistence.entity.MockExamEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MockExamJpaRepository extends JpaRepository<MockExamEntity, UUID> {
    List<MockExamEntity> findByStudentIdOrderByStartedAtDesc(UUID studentId);

    long countByStudentIdAndMode(UUID studentId, String mode);

    boolean existsByStudentIdAndModeAndScorePercent(UUID studentId, String mode, Integer scorePercent);

    long countByStudentIdAndModeAndStartedAtGreaterThanEqual(UUID studentId, String mode, Instant from);
}
