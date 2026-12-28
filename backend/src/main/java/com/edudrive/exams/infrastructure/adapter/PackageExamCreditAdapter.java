package com.edudrive.exams.infrastructure.adapter;

import com.edudrive.exams.domain.port.ExamCreditPort;
import com.edudrive.exams.infrastructure.persistence.repository.MockExamJpaRepository;
import com.edudrive.packages.domain.port.StudentPackages;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PackageExamCreditAdapter implements ExamCreditPort {
    private final StudentPackages packages;
    private final MockExamJpaRepository exams;
    private final Clock clock;

    public PackageExamCreditAdapter(StudentPackages packages, MockExamJpaRepository exams, Clock clock) {
        this.packages = packages;
        this.exams = exams;
        this.clock = clock;
    }

    public boolean canStartMockExam(UUID studentId, long alreadyTaken) {
        return packages.findActive(studentId)
                .filter(p -> p.isUsable(LocalDate.now(clock)))
                .map(p -> exams.countByStudentIdAndModeAndStartedAtGreaterThanEqual(
                                studentId, "NORMAL",
                                p.startsOn().atStartOfDay(clock.getZone()).toInstant())
                        < p.totalMockExams() - p.usedMockExams())
                .orElse(false);
    }
}
