// repository/MockExamJpaRepository.java
package com.edudrive.exams.infrastructure.persistence.repository;
import com.edudrive.exams.infrastructure.persistence.entity.MockExamEntity;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MockExamJpaRepository extends JpaRepository<MockExamEntity, UUID> {
    List<MockExamEntity> findByStudentIdOrderByStartedAtDesc(UUID studentId);
    long countByStudentIdAndMode(UUID studentId, String mode);
    boolean existsByStudentIdAndModeAndScorePercent(UUID studentId, String mode, Integer scorePercent);
}