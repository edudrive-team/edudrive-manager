package com.edudrive.pedagogy.domain.port;

import com.edudrive.pedagogy.domain.model.Assessment;

import java.util.List;

public interface AssessmentRepositoryPort {

    Assessment save(Assessment assessment);

    boolean existsByLessonId(Long lessonId);

    List<Assessment> findByStudentIdOrderByCreatedAt(Long studentId);
}