// ReadinessService.java : pondérations configurables
package com.edudrive.exams.application.service;

import com.edudrive.exams.domain.model.ReadinessScore;
import com.edudrive.exams.domain.port.Readiness;
import com.edudrive.exams.infrastructure.persistence.repository.MockExamJpaRepository;
import com.edudrive.pedagogy.application.service.BadgeService;
import com.edudrive.pedagogy.domain.port.ProgressQuery;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ReadinessService implements Readiness {
    private final ProgressQuery progress;
    private final BadgeService stats;
    private final MockExamJpaRepository mocks;
    private final Clock clock;
    private final ReadinessScore.Weights weights;
    private final int threshold;

    public ReadinessService(ProgressQuery progress, BadgeService stats,
            MockExamJpaRepository mocks, Clock clock,
            @Value("${edudrive.exams.weight.competencies:50}") int c,
            @Value("${edudrive.exams.weight.hours:20}") int h,
            @Value("${edudrive.exams.weight.regularity:10}") int r,
            @Value("${edudrive.exams.weight.mocks:20}") int m,
            @Value("${edudrive.exams.target-hours:20}") int targetHours,
            @Value("${edudrive.exams.ready-threshold:75}") int threshold) {
        this.progress = progress;
        this.stats = stats;
        this.mocks = mocks;
        this.clock = clock;
        this.weights = new ReadinessScore.Weights(c, h, r, m, targetHours);
        this.threshold = threshold;
    }

    public Result of(UUID studentId) {
        var summary = progress.summary(studentId);
        var s = stats.stats(studentId);
        double mockAverage = mocks.findByStudentIdOrderByStartedAtDesc(studentId).stream()
                .filter(e -> e.mode.equals("NORMAL") && e.scorePercent != null)
                .limit(3).mapToInt(e -> e.scorePercent).average().orElse(0);
        int score = ReadinessScore.compute(summary.mastery(), s.hoursDone(), s.streakWeeks(),
                mockAverage, weights);
        boolean eligible = score >= threshold;
        // hypothèse : environ 5 points gagnés par semaine
        long weeks = eligible ? 2 : 2 + (long) Math.ceil((threshold - score) / 5.0);
        return new Result(score, eligible, LocalDate.now(clock).plusWeeks(weeks),
                summary.weakCompetencies());
    }
}