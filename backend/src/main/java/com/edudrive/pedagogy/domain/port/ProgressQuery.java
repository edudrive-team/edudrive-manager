package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

import com.edudrive.pedagogy.domain.model.ProgressSummary;

/** API publique de lecture de la progression (utilisée aussi par le module exams). */
public interface ProgressQuery {
    ProgressSummary summary(UUID studentId);
}