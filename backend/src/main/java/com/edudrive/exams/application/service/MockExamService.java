// MockExamService.java : tirage, chronomètre, correction, révision ciblée
package com.edudrive.exams.application.service;

import com.edudrive.exams.domain.port.*;
import com.edudrive.exams.infrastructure.persistence.entity.*;
import com.edudrive.exams.infrastructure.persistence.repository.*;
import com.edudrive.pedagogy.application.service.PedagogyException;
import com.edudrive.pedagogy.application.service.PedagogyException.Type;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MockExamService {
    public enum Mode { NORMAL, WEAK_THEMES, MISSED }
    public record QuestionView(Long id, String theme, String statement, String imageUrl, List<String> choices) { }
    public record Started(UUID examId, Instant expiresAt, List<QuestionView> questions) { }
    public record Correction(Long questionId, Integer chosen, int correct, String explanation) { }
    public record Graded(int scorePercent, boolean passed, List<Correction> corrections) { }
    public record Summary(UUID id, String mode, Instant startedAt, Integer scorePercent, Boolean passed) { }
    public record ReadinessReached(UUID studentId, int score) { }

    private final QuestionJpaRepository questions;
    private final MockExamJpaRepository exams;
    private final ExamCreditPort credit;
    private final Readiness readiness;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final int count;
    private final int minutes;
    private final int passPercent;

    public MockExamService(QuestionJpaRepository questions, MockExamJpaRepository exams,
            ExamCreditPort credit, Readiness readiness, ApplicationEventPublisher events, Clock clock,
            @Value("${edudrive.exams.question-count:40}") int count,
            @Value("${edudrive.exams.duration-minutes:30}") int minutes,
            @Value("${edudrive.exams.pass-percent:80}") int passPercent) {
        this.questions = questions;
        this.exams = exams;
        this.credit = credit;
        this.readiness = readiness;
        this.events = events;
        this.clock = clock;
        this.count = count;
        this.minutes = minutes;
        this.passPercent = passPercent;
    }

    public Started start(UUID studentId, Mode mode) {
        if (mode == Mode.NORMAL && !credit.canStartMockExam(studentId,
                exams.countByStudentIdAndMode(studentId, "NORMAL"))) {
            throw new PedagogyException(Type.FORBIDDEN, "Quota d'examens blancs épuisé");
        }
        List<QuestionEntity> pool = new ArrayList<>(questions.findByActiveTrue());
        if (mode != Mode.NORMAL) pool = revision(studentId, mode, pool);
        if (pool.isEmpty()) throw new PedagogyException(Type.INVALID, "Aucune question disponible");
        Collections.shuffle(pool);
        pool = pool.stream().limit(count).toList();

        MockExamEntity e = new MockExamEntity();
        e.id = UUID.randomUUID();
        e.studentId = studentId;
        e.mode = mode.name();
        e.startedAt = clock.instant();
        e.expiresAt = e.startedAt.plus(Duration.ofMinutes(minutes));
        for (QuestionEntity q : pool) {
            AnswerValue a = new AnswerValue();
            a.questionId = q.id;
            e.answers.add(a);
        }
        exams.save(e);
        return new Started(e.id, e.expiresAt, pool.stream()
                .map(q -> new QuestionView(q.id, q.theme, q.statement, q.imageUrl, List.copyOf(q.choices)))
                .toList());
    }

    public Graded submit(UUID studentId, UUID examId, Map<Long, Integer> answers) {
        MockExamEntity e = exams.findById(examId)
                .filter(x -> x.studentId.equals(studentId))
                .orElseThrow(() -> new PedagogyException(Type.FORBIDDEN, "Examen non autorisé"));
        if (e.submittedAt != null) throw new PedagogyException(Type.CONFLICT, "Examen déjà remis");
        Instant now = clock.instant();
        boolean late = now.isAfter(e.expiresAt.plusSeconds(30));
        Map<Long, QuestionEntity> byId = questions
                .findAllById(e.answers.stream().map(a -> a.questionId).toList()).stream()
                .collect(Collectors.toMap(q -> q.id, Function.identity()));

        List<Correction> corrections = new ArrayList<>();
        int good = 0;
        for (AnswerValue a : e.answers) {
            a.chosenIndex = late ? null : answers.get(a.questionId);
            QuestionEntity q = byId.get(a.questionId);
            if (a.chosenIndex != null && a.chosenIndex == q.correctIndex) good++;
            corrections.add(new Correction(q.id, a.chosenIndex, q.correctIndex, q.explanation));
        }
        e.submittedAt = now;
        e.scorePercent = 100 * good / e.answers.size();
        e.passed = e.scorePercent >= passPercent;
        exams.save(e);

        var ready = readiness.of(studentId);
        if (ready.eligible()) events.publishEvent(new ReadinessReached(studentId, ready.score()));
        return new Graded(e.scorePercent, e.passed, corrections);
    }

    @Transactional(readOnly = true)
    public List<Summary> history(UUID studentId) {
        return exams.findByStudentIdOrderByStartedAtDesc(studentId).stream()
                .map(e -> new Summary(e.id, e.mode, e.startedAt, e.scorePercent, e.passed))
                .toList();
    }

    private List<QuestionEntity> revision(UUID studentId, Mode mode, List<QuestionEntity> pool) {
        Map<Long, QuestionEntity> byId = pool.stream()
                .collect(Collectors.toMap(q -> q.id, Function.identity()));
        List<QuestionEntity> missed = exams.findByStudentIdOrderByStartedAtDesc(studentId).stream()
                .filter(e -> e.submittedAt != null)
                .flatMap(e -> e.answers.stream())
                .filter(a -> byId.containsKey(a.questionId)
                        && (a.chosenIndex == null || a.chosenIndex != byId.get(a.questionId).correctIndex))
                .map(a -> byId.get(a.questionId))
                .toList();
        if (mode == Mode.MISSED) return new ArrayList<>(new LinkedHashSet<>(missed));
        List<String> weak = missed.stream()
                .collect(Collectors.groupingBy(q -> q.theme, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(3).map(Map.Entry::getKey).toList();
        return new ArrayList<>(pool.stream().filter(q -> weak.contains(q.theme)).toList());
    }
}