package com.edudrive.exams;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.edudrive.exams.domain.model.ReadinessScore;
import org.junit.jupiter.api.Test;

class ReadinessScoreTest {
    private final ReadinessScore.Weights w = new ReadinessScore.Weights(50, 20, 10, 20, 20);

    @Test
    void zeroEtCent() {
        assertEquals(0, ReadinessScore.compute(0, 0, 0, 0, w));
        assertEquals(100, ReadinessScore.compute(1, 40, 8, 100, w));
    }

    @Test
    void moitie() {
        assertEquals(50, ReadinessScore.compute(0.5, 10, 2, 50, w));
    }
}