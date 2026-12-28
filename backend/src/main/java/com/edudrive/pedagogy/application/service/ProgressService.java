
package com.edudrive.pedagogy.application.service;

import com.edudrive.pedagogy.domain.model.*;
import com.edudrive.pedagogy.domain.port.AssessmentRepositoryPort;
import com.edudrive.pedagogy.domain.port.CompetencyRepositoryPort;
import com.edudrive.pedagogy.domain.port.ProgressQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ProgressService implements ProgressQuery {

    private final AssessmentRepositoryPort assessments;
    private final CompetencyRepositoryPort competencies;

    public ProgressService(AssessmentRepositoryPort assessments,
                           CompetencyRepositoryPort competencies) {
        this.assessments = assessments;
        this.competencies = competencies;
    }

    @Override
    public ProgressSummary summary(UUID studentId) {
        List<Assessment> history =
                assessments.findByStudentIdOrderByCreatedAt(studentId);

        Map<Long, CompetencyLevel> latest = new HashMap<>();

        history.forEach(a -> a.items().stream()
                .filter(i -> i.level() != CompetencyLevel.NOT_ADDRESSED)
                .forEach(i -> latest.put(i.competencyId(), i.level())));

        List<Competency> evaluated =
                competencies.findAllByIds(latest.keySet());

        Map<String, Double> domainAverages = evaluated.stream()
                .collect(Collectors.groupingBy(
                        Competency::domainLabel,
                        TreeMap::new,
                        Collectors.averagingInt(
                                c -> latest.get(c.id()).value()
                        )
                ));

        List<String> weak = evaluated.stream()
                .filter(c -> latest.get(c.id()).value()
                        <= CompetencyLevel.IN_PROGRESS.value())
                .map(Competency::label)
                .sorted()
                .toList();

        double global = latest.values().stream()
                .mapToInt(CompetencyLevel::value)
                .average()
                .orElse(0);

        List<ProgressSummary.TimelinePoint> timeline = history.stream()
                .map(a -> new ProgressSummary.TimelinePoint(
                        a.createdAt(), average(a)
                ))
                .toList();

               int total = competencies.findAll().size();
        double mastery = total == 0 ? 0
                : latest.values().stream().mapToInt(CompetencyLevel::value).sum() / (4.0 * total);

        return new ProgressSummary(
                studentId, history.size(), global,
                domainAverages, weak, timeline, mastery
        );
    }

    private double average(Assessment assessment) {
        return assessment.items().stream()
                .filter(i -> i.level() != CompetencyLevel.NOT_ADDRESSED)
                .mapToInt(i -> i.level().value())
                .average()
                .orElse(0);
    }
}
