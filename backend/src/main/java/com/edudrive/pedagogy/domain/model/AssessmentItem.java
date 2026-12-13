package com.edudrive.pedagogy.domain.model;

public record AssessmentItem(
        Long competencyId,
        CompetencyLevel level,
        String comment
) {
}