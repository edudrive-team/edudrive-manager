package com.edudrive.pedagogy.application.service;

import java.util.UUID;

import com.edudrive.pedagogy.application.service.PedagogyException.Type;
import com.edudrive.pedagogy.domain.event.AssessmentSubmittedEvent;
import com.edudrive.pedagogy.domain.model.Assessment;
import com.edudrive.pedagogy.domain.model.AssessmentItem;
import com.edudrive.pedagogy.domain.port.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AssessmentService {

    private final AssessmentRepositoryPort assessments;
    private final CompetencyRepositoryPort competencies;
    private final StudentAccessPort students;
    private final LessonReadPort lessons;
    private final EventPublisherPort events;
    private final Clock clock;

    public AssessmentService(AssessmentRepositoryPort assessments,
                             CompetencyRepositoryPort competencies,
                             StudentAccessPort students,
                             LessonReadPort lessons,
                             EventPublisherPort events,
                             Clock clock) {
        this.assessments = assessments;
        this.competencies = competencies;
        this.students = students;
        this.lessons = lessons;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Assessment submit(UUID lessonId, UUID studentId, UUID instructorId,
                             String comment, List<AssessmentItem> items) {
        if (!students.isActiveStudent(studentId)) {
            throw new PedagogyException(Type.INVALID, "Élève inactif ou inconnu");
        }
        if (!lessons.lessonBelongsTo(lessonId, instructorId, studentId)) {
            throw new PedagogyException(Type.FORBIDDEN, "Leçon non autorisée");
        }
        if (assessments.existsByLessonId(lessonId)) {
            throw new PedagogyException(Type.CONFLICT, "Leçon déjà évaluée");
        }
        validate(items);

        Assessment saved = assessments.save(new Assessment(
                null, lessonId, studentId, instructorId,
                clock.instant(), comment, List.copyOf(items)));

        events.publish(new AssessmentSubmittedEvent(
                saved.id(), studentId, lessonId, saved.createdAt()));
        return saved;
    }

    private void validate(List<AssessmentItem> items) {
        if (items == null || items.isEmpty()) {
            throw new PedagogyException(Type.INVALID, "Aucune compétence évaluée");
        }
        if (items.stream().anyMatch(i -> i == null || i.competencyId() == null || i.level() == null)) {
            throw new PedagogyException(Type.INVALID, "Évaluation incomplète");
        }
        Set<Long> ids = items.stream()
                .map(AssessmentItem::competencyId)
                .collect(Collectors.toSet());
        if (ids.size() != items.size()) {
            throw new PedagogyException(Type.INVALID, "Compétence en double");
        }
        if (competencies.findAllByIds(ids).size() != ids.size()) {
            throw new PedagogyException(Type.INVALID, "Compétence inconnue");
        }
    }
}