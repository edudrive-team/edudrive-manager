// AssessmentRepositoryPort.java (remplacer)
package com.edudrive.pedagogy.domain.port;
import com.edudrive.pedagogy.domain.model.Assessment;
import java.util.*;
public interface AssessmentRepositoryPort {
    Assessment save(Assessment assessment);
    boolean existsByLessonId(UUID lessonId);
    Optional<Assessment> findById(Long id);
    List<Assessment> findByStudentIdOrderByCreatedAt(UUID studentId);
}