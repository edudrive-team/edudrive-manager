package com.edudrive.pedagogy.domain.model;

import java.util.UUID;

import java.time.Instant;
import java.util.List;

public record Assessment(
        Long id,
        UUID lessonId,
        UUID studentId,
        UUID instructorId,
        Instant createdAt,
        String comment,
        List<AssessmentItem> items
) {
}