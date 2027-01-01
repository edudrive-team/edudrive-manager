
package com.edudrive.exams;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.edudrive.exams.web.controller.ExamController.QuestionRequest;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.util.List;

import org.junit.jupiter.api.Test;

class QuestionRequestValidationTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void questionValide() {
        QuestionRequest request = new QuestionRequest(
                "Signalisation",
                1,
                "Que signifie un panneau STOP ?",
                null,
                "L'arrêt complet est obligatoire.",
                List.of(
                        "Ralentir",
                        "Marquer l'arrêt",
                        "Klaxonner"
                ),
                1
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void refuseUneQuestionAvecUnSeulChoix() {
        QuestionRequest request = new QuestionRequest(
                "Signalisation",
                1,
                "Que signifie un panneau STOP ?",
                null,
                "L'arrêt complet est obligatoire.",
                List.of("Ralentir"),
                0
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void refuseUneDifficulteHorsLimites() {
        QuestionRequest request = new QuestionRequest(
                "Signalisation",
                5,
                "Que signifie un panneau STOP ?",
                null,
                "L'arrêt complet est obligatoire.",
                List.of("Ralentir", "Marquer l'arrêt"),
                0
        );

        assertFalse(validator.validate(request).isEmpty());
    }
}
