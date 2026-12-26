// exams/infrastructure/adapter/PerfectMockAdapter.java : alimente le badge 100 %
package com.edudrive.exams.infrastructure.adapter;
import com.edudrive.exams.infrastructure.persistence.repository.MockExamJpaRepository;
import com.edudrive.pedagogy.domain.port.MockExamPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PerfectMockAdapter implements MockExamPort {
    private final MockExamJpaRepository repo;
    public PerfectMockAdapter(MockExamJpaRepository repo) { this.repo = repo; }
    public boolean hasPerfectMockExam(UUID studentId) {
        return repo.existsByStudentIdAndModeAndScorePercent(studentId, "NORMAL", 100);
    }
}