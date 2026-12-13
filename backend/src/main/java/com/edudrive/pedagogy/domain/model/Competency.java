package com.edudrive.pedagogy.domain.model;

public record Competency(
        Long id,
        String code,
        String label,
        String domainCode,
        String domainLabel
) {
}
