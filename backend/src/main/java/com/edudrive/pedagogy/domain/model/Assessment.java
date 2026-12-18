package com.edudrive.pedagogy.domain.model;

import java.time.Instant;
import java.util.List;

public record Assessment(
        Long id,
        Long lessonId,
        Long studentId,
        Long instructorId,
        Instant createdAt,
        String comment,
        List<AssessmentItem> items
) {
}