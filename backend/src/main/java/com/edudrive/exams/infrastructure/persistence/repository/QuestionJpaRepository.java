
package com.edudrive.exams.infrastructure.persistence.repository;

import com.edudrive.exams.infrastructure.persistence.entity.QuestionEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuestionJpaRepository
        extends JpaRepository<QuestionEntity, Long> {

    List<QuestionEntity> findByActiveTrue();

    List<QuestionEntity> findAllByOrderByThemeAscDifficultyAscIdAsc();
}
