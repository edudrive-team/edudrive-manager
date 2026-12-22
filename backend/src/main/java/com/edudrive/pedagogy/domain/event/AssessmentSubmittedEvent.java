package com.edudrive.pedagogy.domain.event;

import java.time.Instant;

public record AssessmentSubmittedEvent(
        Long assessmentId,
        Long studentId,
        Long lessonId,
        Instant at
) {
}