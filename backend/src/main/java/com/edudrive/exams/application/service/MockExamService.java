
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

    public enum Mode {
        NORMAL,
        WEAK_THEMES,
        MISSED
    }

    public record QuestionView(
            Long id,
            String theme,
            String statement,
            String imageUrl,
            List<String> choices
    ) { }

    public record Started(
            UUID examId,
            Instant expiresAt,
            List<QuestionView> questions
    ) { }

    public record Correction(
            Long questionId,
            Integer chosen,
            int correct,
            String explanation
    ) { }

    public record Graded(
            int scorePercent,
            boolean passed,
            List<Correction> corrections
    ) { }

    public record Summary(
            UUID id,
            String mode,
            Instant startedAt,
            Integer scorePercent,
            Boolean passed
    ) { }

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

    public MockExamService(
            QuestionJpaRepository questions,
            MockExamJpaRepository exams,
            ExamCreditPort credit,
            Readiness readiness,
            ApplicationEventPublisher events,
            Clock clock,
            @Value("${edudrive.exams.question-count:40}") int count,
            @Value("${edudrive.exams.duration-minutes:30}") int minutes,
            @Value("${edudrive.exams.pass-percent:80}") int passPercent
    ) {
        this.questions = questions;
        this.exams = exams;
        this.credit = credit;
        this.readiness = readiness;
        this.events = events;
        this.clock = clock;
        this.count = count;
        this.minutes = minutes;
        this.passPercent = passPercent;

        if (count < 1 || minutes < 1 || passPercent < 0 || passPercent > 100) {
            throw new IllegalArgumentException(
                    "Configuration des examens blancs invalide"
            );
        }
    }

    public Started start(UUID studentId, Mode mode) {

        if (mode == Mode.NORMAL && !credit.canStartMockExam(
                studentId,
                exams.countByStudentIdAndMode(studentId, "NORMAL")
        )) {
            throw new PedagogyException(
                    Type.FORBIDDEN,
                    "Quota d'examens blancs épuisé"
            );
        }

        List<QuestionEntity> pool =
                new ArrayList<>(questions.findByActiveTrue());

        if (mode != Mode.NORMAL) {
            pool = revision(studentId, mode, pool);
        }

        if (pool.isEmpty()) {
            throw new PedagogyException(
                    Type.INVALID,
                    "Aucune question disponible pour cet examen"
            );
        }

        // Un examen normal doit contenir le nombre de questions configuré.
        if (mode == Mode.NORMAL && pool.size() < count) {
            throw new PedagogyException(
                    Type.INVALID,
                    "Banque de questions insuffisante : "
                            + pool.size() + " question(s) disponible(s), "
                            + count + " nécessaire(s)."
            );
        }

        Collections.shuffle(pool);

        pool = pool.stream()
                .limit(count)
                .toList();

        MockExamEntity exam = new MockExamEntity();
        exam.id = UUID.randomUUID();
        exam.studentId = studentId;
        exam.mode = mode.name();
        exam.startedAt = clock.instant();
        exam.expiresAt = exam.startedAt.plus(
                Duration.ofMinutes(minutes)
        );

        for (QuestionEntity question : pool) {
            AnswerValue answer = new AnswerValue();
            answer.questionId = question.id;
            exam.answers.add(answer);
        }

        exams.save(exam);

        return new Started(
                exam.id,
                exam.expiresAt,
                pool.stream()
                        .map(question -> new QuestionView(
                                question.id,
                                question.theme,
                                question.statement,
                                question.imageUrl,
                                List.copyOf(question.choices)
                        ))
                        .toList()
        );
    }

    public Graded submit(
            UUID studentId,
            UUID examId,
            Map<Long, Integer> answers
    ) {
        MockExamEntity exam = exams.findById(examId)
                .filter(existing -> existing.studentId.equals(studentId))
                .orElseThrow(() -> new PedagogyException(
                        Type.FORBIDDEN,
                        "Examen non autorisé"
                ));

        if (exam.submittedAt != null) {
            throw new PedagogyException(
                    Type.CONFLICT,
                    "Examen déjà remis"
            );
        }

        Instant now = clock.instant();

        boolean late = now.isAfter(
                exam.expiresAt.plusSeconds(30)
        );

        Map<Long, QuestionEntity> byId = questions
                .findAllById(
                        exam.answers.stream()
                                .map(answer -> answer.questionId)
                                .toList()
                )
                .stream()
                .collect(Collectors.toMap(
                        question -> question.id,
                        Function.identity()
                ));

        List<Correction> corrections = new ArrayList<>();
        int good = 0;

        for (AnswerValue answer : exam.answers) {

            answer.chosenIndex = late
                    ? null
                    : answers.get(answer.questionId);

            QuestionEntity question = byId.get(answer.questionId);

            if (question == null) {
                throw new PedagogyException(
                        Type.INVALID,
                        "Une question de cet examen est introuvable"
                );
            }

            if (answer.chosenIndex != null
                    && answer.chosenIndex == question.correctIndex) {
                good++;
            }

            corrections.add(new Correction(
                    question.id,
                    answer.chosenIndex,
                    question.correctIndex,
                    question.explanation
            ));
        }

        exam.submittedAt = now;
        exam.scorePercent = 100 * good / exam.answers.size();
        exam.passed = exam.scorePercent >= passPercent;

        exams.save(exam);

        var ready = readiness.of(studentId);

        if (ready.eligible()) {
            events.publishEvent(
                    new ReadinessReached(studentId, ready.score())
            );
        }

        return new Graded(
                exam.scorePercent,
                exam.passed,
                corrections
        );
    }

    @Transactional(readOnly = true)
    public List<Summary> history(UUID studentId) {
        return exams.findByStudentIdOrderByStartedAtDesc(studentId)
                .stream()
                .map(exam -> new Summary(
                        exam.id,
                        exam.mode,
                        exam.startedAt,
                        exam.scorePercent,
                        exam.passed
                ))
                .toList();
    }

    private List<QuestionEntity> revision(
            UUID studentId,
            Mode mode,
            List<QuestionEntity> pool
    ) {
        Map<Long, QuestionEntity> byId = pool.stream()
                .collect(Collectors.toMap(
                        question -> question.id,
                        Function.identity()
                ));

        List<QuestionEntity> missed = exams
                .findByStudentIdOrderByStartedAtDesc(studentId)
                .stream()
                .filter(exam -> exam.submittedAt != null)
                .flatMap(exam -> exam.answers.stream())
                .filter(answer ->
                        byId.containsKey(answer.questionId)
                                && (
                                        answer.chosenIndex == null
                                        || answer.chosenIndex
                                        != byId.get(answer.questionId).correctIndex
                                )
                )
                .map(answer -> byId.get(answer.questionId))
                .toList();

        if (mode == Mode.MISSED) {
            return new ArrayList<>(
                    new LinkedHashSet<>(missed)
            );
        }

        List<String> weakThemes = missed.stream()
                .collect(Collectors.groupingBy(
                        question -> question.theme,
                        Collectors.counting()
                ))
                .entrySet()
                .stream()
                .sorted(
                        Map.Entry.<String, Long>comparingByValue()
                                .reversed()
                )
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();

        return new ArrayList<>(
                pool.stream()
                        .filter(question ->
                                weakThemes.contains(question.theme)
                        )
                        .toList()
        );
    }
}
