package com.edudrive.pedagogy.domain.event;

import java.util.UUID;

import java.time.Instant;

public record AssessmentSubmittedEvent(
        Long assessmentId,
        UUID studentId,
        UUID lessonId,
        Instant at
) {
}