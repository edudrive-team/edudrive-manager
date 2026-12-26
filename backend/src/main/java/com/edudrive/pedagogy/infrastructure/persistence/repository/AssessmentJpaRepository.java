package com.edudrive.pedagogy.infrastructure.persistence.repository;

import com.edudrive.pedagogy.infrastructure.persistence.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.*;

public interface AssessmentJpaRepository extends JpaRepository<AssessmentEntity, Long> {

    boolean existsByLessonId(UUID lessonId);

    List<AssessmentEntity> findByStudentIdOrderByCreatedAt(UUID studentId);
}