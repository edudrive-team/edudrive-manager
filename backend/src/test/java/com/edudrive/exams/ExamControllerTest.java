
package com.edudrive.exams;

import static com.edudrive.users.domain.model.UserRole.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.edudrive.exams.application.service.MockExamService;
import com.edudrive.exams.domain.port.Readiness;
import com.edudrive.exams.infrastructure.persistence.entity.QuestionEntity;
import com.edudrive.exams.infrastructure.persistence.repository.DrivingExamJpaRepository;
import com.edudrive.exams.infrastructure.persistence.repository.QuestionJpaRepository;
import com.edudrive.exams.web.controller.ExamController;
import com.edudrive.pedagogy.web.PedagogyAccess;
import com.edudrive.security.ApiException;
import com.edudrive.security.AuthenticatedUser;

import java.security.Principal;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExamControllerTest {

    private MockExamService mocks;
    private Readiness readiness;
    private DrivingExamJpaRepository driving;
    private QuestionJpaRepository questions;
    private PedagogyAccess access;
    private ExamController controller;

    private final UUID adminId = UUID.randomUUID();
    private final UUID studentId = UUID.randomUUID();

    private Principal admin;
    private Principal student;

    @BeforeEach
    void setUp() {
        mocks = mock(MockExamService.class);
        readiness = mock(Readiness.class);
        driving = mock(DrivingExamJpaRepository.class);
        questions = mock(QuestionJpaRepository.class);
        access = mock(PedagogyAccess.class);

        controller = new ExamController(
                mocks, readiness, driving, questions, access
        );

        admin = new AuthenticatedUser(adminId, ADMIN);
        student = new AuthenticatedUser(studentId, STUDENT);
    }

    @Test
    void adminCanListQuestions() {
        when(access.require(admin, ADMIN))
                .thenReturn((AuthenticatedUser) admin);

        when(questions.findAllByOrderByThemeAscDifficultyAscIdAsc())
                .thenReturn(java.util.List.of());

        var result = controller.listQuestions(admin);

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(access).require(admin, ADMIN);
        verify(questions).findAllByOrderByThemeAscDifficultyAscIdAsc();
    }

    @Test
    void studentCannotListQuestions() {
        when(access.require(student, ADMIN))
                .thenThrow(new ApiException(
                        ApiException.Kind.FORBIDDEN,
                        "FORBIDDEN",
                        "Droits insuffisants."
                ));

        var error = assertThrows(
                ApiException.class,
                () -> controller.listQuestions(student)
        );

        assertEquals(ApiException.Kind.FORBIDDEN, error.getKind());

        verifyNoInteractions(questions);
    }

    @Test
    void adminCanDisableExistingQuestion() {
        when(access.require(admin, ADMIN))
                .thenReturn((AuthenticatedUser) admin);

        QuestionEntity question = new QuestionEntity();
        question.id = 10L;
        question.active = true;

        when(questions.findById(10L))
                .thenReturn(Optional.of(question));

        controller.disable(10L, admin);

        assertFalse(question.active);
        verify(questions).save(question);
    }

    @Test
    void disablingUnknownQuestionDoesNotSaveAnything() {
        when(access.require(admin, ADMIN))
                .thenReturn((AuthenticatedUser) admin);

        when(questions.findById(999L))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(() -> controller.disable(999L, admin));

        verify(questions, never()).save(any());
    }
}
