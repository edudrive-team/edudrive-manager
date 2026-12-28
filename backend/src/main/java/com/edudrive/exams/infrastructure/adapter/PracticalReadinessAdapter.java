package com.edudrive.exams.infrastructure.adapter;

import org.springframework.context.annotation.Fallback;
import com.edudrive.exams.domain.port.Readiness;
import com.edudrive.planning.domain.port.ExamReadiness;
import com.edudrive.planning.domain.port.PracticalExamSchedule;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;


@Component
@Fallback
public class PracticalReadinessAdapter implements ExamReadiness {
    private final Readiness readiness;
    private final PracticalExamSchedule schedule;
    private final Clock clock;

    public PracticalReadinessAdapter(Readiness readiness, PracticalExamSchedule schedule, Clock clock) {
        this.readiness = readiness;
        this.schedule = schedule;
        this.clock = clock;
    }

    public Assessment assess(UUID studentId, String licenseCategory) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        LocalDate next = schedule.forStudent(studentId, now, now.plusDays(31)).stream()
                .filter(s -> "SCHEDULED".equals(s.sessionStatus())
                        && "ACTIVE".equals(s.registrationStatus())
                        && s.startTime().isAfter(now))
                .map(s -> s.startTime().atZoneSameInstant(clock.getZone()).toLocalDate())
                .min(Comparator.naturalOrder())
                .orElse(null);
        return new Assessment(readiness.of(studentId).eligible(), next);
    }
}