// AssessmentAdapter.java
package com.edudrive.pedagogy.infrastructure.persistence;

import com.edudrive.pedagogy.domain.model.*;
import com.edudrive.pedagogy.domain.port.AssessmentRepositoryPort;
import com.edudrive.pedagogy.infrastructure.persistence.entity.*;
import com.edudrive.pedagogy.infrastructure.persistence.repository.AssessmentJpaRepository;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class AssessmentAdapter implements AssessmentRepositoryPort {
    private final AssessmentJpaRepository repo;
    public AssessmentAdapter(AssessmentJpaRepository repo) { this.repo = repo; }

    public Assessment save(Assessment a) {
        AssessmentEntity e = new AssessmentEntity();
        e.lessonId = a.lessonId();
        e.studentId = a.studentId();
        e.instructorId = a.instructorId();
        e.createdAt = a.createdAt();
        e.comment = a.comment();
        for (AssessmentItem i : a.items()) {
            AssessmentItemValue v = new AssessmentItemValue();
            v.competencyId = i.competencyId();
            v.level = i.level().value();
            v.comment = i.comment();
            e.items.add(v);
        }
        return toDomain(repo.saveAndFlush(e));
    }

    public boolean existsByLessonId(UUID lessonId) { return repo.existsByLessonId(lessonId); }

    public Optional<Assessment> findById(Long id) { return repo.findById(id).map(this::toDomain); }

    public List<Assessment> findByStudentIdOrderByCreatedAt(UUID studentId) {
        return repo.findByStudentIdOrderByCreatedAt(studentId).stream().map(this::toDomain).toList();
    }

    private Assessment toDomain(AssessmentEntity e) {
        return new Assessment(e.id, e.lessonId, e.studentId, e.instructorId, e.createdAt, e.comment,
                e.items.stream().map(v -> new AssessmentItem(
                        v.competencyId, CompetencyLevel.fromValue(v.level), v.comment)).toList());
    }
}