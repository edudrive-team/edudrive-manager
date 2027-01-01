
package com.edudrive.exams;

import com.edudrive.exams.application.service.MockExamService;
import com.edudrive.exams.domain.port.ExamCreditPort;
import com.edudrive.exams.domain.port.Readiness;
import com.edudrive.exams.infrastructure.persistence.entity.AnswerValue;
import com.edudrive.exams.infrastructure.persistence.entity.MockExamEntity;
import com.edudrive.exams.infrastructure.persistence.entity.QuestionEntity;
import com.edudrive.exams.infrastructure.persistence.repository.MockExamJpaRepository;
import com.edudrive.exams.infrastructure.persistence.repository.QuestionJpaRepository;
import com.edudrive.pedagogy.application.service.PedagogyException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MockExamServiceTest {

    private QuestionJpaRepository questions;
    private MockExamJpaRepository exams;
    private ExamCreditPort credit;
    private Readiness readiness;
    private ApplicationEventPublisher events;
    private Clock clock;

    private MockExamService service;

    private final UUID studentId = UUID.randomUUID();

    private final Instant now =
            Instant.parse("2027-01-01T18:00:00Z");

    @BeforeEach
    void setUp() {
        questions = mock(QuestionJpaRepository.class);
        exams = mock(MockExamJpaRepository.class);
        credit = mock(ExamCreditPort.class);
        readiness = mock(Readiness.class);
        events = mock(ApplicationEventPublisher.class);

        clock = Clock.fixed(now, ZoneOffset.UTC);

        service = new MockExamService(
                questions,
                exams,
                credit,
                readiness,
                events,
                clock,
                40,
                30,
                80
        );
    }

    private QuestionEntity createQuestion(long id) {
        QuestionEntity question = new QuestionEntity();
        question.id = id;
        question.theme = "Priorité";
        question.difficulty = 1;
        question.statement = "Question " + id;
        question.imageUrl = null;
        question.explanation = "Explication " + id;
        question.correctIndex = 0;
        question.active = true;
        question.choices = List.of("Réponse correcte", "Réponse incorrecte");

        return question;
    }

    private List<QuestionEntity> createQuestions(int count) {
        List<QuestionEntity> result = new ArrayList<>();

        for (int i = 1; i <= count; i++) {
            result.add(createQuestion(i));
        }

        return result;
    }

    @Test
    void shouldStartNormalExamWithFortyQuestions() {
        when(credit.canStartMockExam(studentId, 0L))
                .thenReturn(true);

        when(exams.countByStudentIdAndMode(studentId, "NORMAL"))
                .thenReturn(0L);

        when(questions.findByActiveTrue())
                .thenReturn(createQuestions(40));

        when(exams.save(any(MockExamEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MockExamService.Started started =
                service.start(studentId, MockExamService.Mode.NORMAL);

        assertNotNull(started.examId());
        assertEquals(40, started.questions().size());
        assertEquals(now.plusSeconds(1800), started.expiresAt());

        verify(exams).save(any(MockExamEntity.class));
    }

    @Test
    void shouldRejectNormalExamWhenQuestionBankIsInsufficient() {
        when(credit.canStartMockExam(studentId, 0L))
                .thenReturn(true);

        when(exams.countByStudentIdAndMode(studentId, "NORMAL"))
                .thenReturn(0L);

        when(questions.findByActiveTrue())
                .thenReturn(createQuestions(10));

        assertThrows(
                PedagogyException.class,
                () -> service.start(studentId, MockExamService.Mode.NORMAL)
        );

        verify(exams, never()).save(any(MockExamEntity.class));
    }

    @Test
    void shouldRejectNormalExamWhenQuotaIsExhausted() {
        when(credit.canStartMockExam(studentId, 3L))
                .thenReturn(false);

        when(exams.countByStudentIdAndMode(studentId, "NORMAL"))
                .thenReturn(3L);

        assertThrows(
                PedagogyException.class,
                () -> service.start(studentId, MockExamService.Mode.NORMAL)
        );

        verify(questions, never()).findByActiveTrue();
        verify(exams, never()).save(any(MockExamEntity.class));
    }

    @Test
    void shouldCalculateScoreWhenSubmittingExam() {
        UUID examId = UUID.randomUUID();

        QuestionEntity q1 = createQuestion(1);
        QuestionEntity q2 = createQuestion(2);

        MockExamEntity exam = new MockExamEntity();
        exam.id = examId;
        exam.studentId = studentId;
        exam.mode = "NORMAL";
        exam.startedAt = now;
        exam.expiresAt = now.plusSeconds(1800);

        AnswerValue a1 = new AnswerValue();
        a1.questionId = 1L;

        AnswerValue a2 = new AnswerValue();
        a2.questionId = 2L;

        exam.answers.add(a1);
        exam.answers.add(a2);

        when(exams.findById(examId))
                .thenReturn(Optional.of(exam));

        when(questions.findAllById(any()))
                .thenReturn(List.of(q1, q2));

        when(readiness.of(studentId))
                .thenReturn(new Readiness.Result(
                        50,
                        false,
                        LocalDate.of(2027, 2, 1),
                        List.of()
                ));

        Map<Long, Integer> answers = Map.of(
                1L, 0,
                2L, 1
        );

        MockExamService.Graded result =
                service.submit(studentId, examId, answers);

        assertEquals(50, result.scorePercent());
        assertFalse(result.passed());
        assertEquals(2, result.corrections().size());

        assertEquals(0, result.corrections().get(0).chosen());
        assertEquals(0, result.corrections().get(0).correct());

        assertEquals(1, result.corrections().get(1).chosen());
        assertEquals(0, result.corrections().get(1).correct());

        assertNotNull(exam.submittedAt);
        assertEquals(50, exam.scorePercent);
        assertFalse(exam.passed);

        verify(exams).save(exam);
        verify(events, never()).publishEvent(any());
    }





    @Test
    void shouldReturnOnlyMissedQuestionsInMissedMode() {
        QuestionEntity q1 = createQuestion(1);
        QuestionEntity q2 = createQuestion(2);

        MockExamEntity previousExam = new MockExamEntity();
        previousExam.id = UUID.randomUUID();
        previousExam.studentId = studentId;
        previousExam.mode = "NORMAL";
        previousExam.submittedAt = now;

        AnswerValue a1 = new AnswerValue();
        a1.questionId = 1L;
        a1.chosenIndex = 1; // Mauvaise réponse

        AnswerValue a2 = new AnswerValue();
        a2.questionId = 2L;
        a2.chosenIndex = 0; // Bonne réponse

        previousExam.answers.add(a1);
        previousExam.answers.add(a2);

        when(questions.findByActiveTrue())
                .thenReturn(List.of(q1, q2));

        when(exams.findByStudentIdOrderByStartedAtDesc(studentId))
                .thenReturn(List.of(previousExam));

        when(exams.save(any(MockExamEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MockExamService.Started started =
                service.start(studentId, MockExamService.Mode.MISSED);

        assertEquals(1, started.questions().size());
        assertEquals(1L, started.questions().get(0).id());

        verify(exams).save(any(MockExamEntity.class));
    }

    @Test
    void shouldReturnQuestionsFromWeakThemes() {
        QuestionEntity q1 = createQuestion(1);
        QuestionEntity q2 = createQuestion(2);
        QuestionEntity q3 = createQuestion(3);

        q1.theme = "Priorité";
        q2.theme = "Priorité";
        q3.theme = "Signalisation";

        MockExamEntity previousExam = new MockExamEntity();
        previousExam.id = UUID.randomUUID();
        previousExam.studentId = studentId;
        previousExam.mode = "NORMAL";
        previousExam.submittedAt = now;

        AnswerValue a1 = new AnswerValue();
        a1.questionId = 1L;
        a1.chosenIndex = 1;

        previousExam.answers.add(a1);

        when(questions.findByActiveTrue())
                .thenReturn(List.of(q1, q2, q3));

        when(exams.findByStudentIdOrderByStartedAtDesc(studentId))
                .thenReturn(List.of(previousExam));

        when(exams.save(any(MockExamEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MockExamService.Started started =
                service.start(studentId, MockExamService.Mode.WEAK_THEMES);

        assertEquals(2, started.questions().size());

        assertTrue(started.questions().stream()
                .allMatch(question -> question.theme().equals("Priorité")));
    }

}
