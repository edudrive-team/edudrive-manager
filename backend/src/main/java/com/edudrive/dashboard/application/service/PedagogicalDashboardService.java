package com.edudrive.dashboard.application.service;

import com.edudrive.pedagogy.domain.port.ProgressQuery;
import com.edudrive.exams.application.service.MockExamService;
import com.edudrive.users.domain.model.StudentStatus;
import com.edudrive.users.domain.port.AccountDirectory;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Agrège la progression actuelle des élèves actifs à partir des ports publics M1 et M3. */
@Service
public class PedagogicalDashboardService {
    public record WeakCompetency(String label, long students) {}
    public record Summary(long evaluatedStudents, Double meanMasteryPercent, List<WeakCompetency> weakCompetencies,
            long gradedMockExams, Double mockPassPercent) {}
    private final AccountDirectory accounts;
    private final ProgressQuery progress;
    private final MockExamService exams;
    public PedagogicalDashboardService(AccountDirectory accounts, ProgressQuery progress, MockExamService exams) {
        this.accounts = accounts; this.progress = progress; this.exams = exams;
    }

    /** Les élèves sans évaluation sont exclus de la moyenne. */
    @Transactional(readOnly = true)
    public Summary current() {
        long evaluated = 0;
        long graded = 0, passed = 0;
        double mastery = 0;
        Map<String, Long> weak = new HashMap<>();
        int page = 0;
        while (true) {
            var result = accounts.searchStudents(new AccountDirectory.StudentSearch(
                null, StudentStatus.ACTIVE, null, null, page, 100));
            for (var student : result.items()) {
                for (var exam : exams.history(student.account().id())) {
                    if (!"NORMAL".equals(exam.mode()) || exam.passed() == null) continue;
                    graded++;
                    if (exam.passed()) passed++;
                }
                var summary = progress.summary(student.account().id());
                if (summary.assessmentCount() == 0) continue;
                evaluated++;
                mastery += summary.mastery() * 100;
                for (var label : new HashSet<>(summary.weakCompetencies())) weak.merge(label, 1L, Long::sum);
            }
            page++;
            if (result.items().isEmpty() || (long) page * 100 >= result.total()) break;
        }
        var ranked = weak.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
            .limit(10).map(e -> new WeakCompetency(e.getKey(), e.getValue())).toList();
        return new Summary(evaluated, evaluated == 0 ? null : mastery / evaluated, ranked,
            graded, graded == 0 ? null : 100.0 * passed / graded);
    }
}
