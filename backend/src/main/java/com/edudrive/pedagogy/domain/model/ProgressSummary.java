package com.edudrive.pedagogy.domain.model;

import java.util.UUID;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Synthèse de progression d'un élève (données du radar, de la courbe et des points faibles). */
public record ProgressSummary(UUID studentId, int assessmentCount, double globalAverage,
                              Map<String, Double> domainAverages, List<String> weakCompetencies,
                              List<TimelinePoint> timeline, double mastery) {
    public record TimelinePoint(Instant date, double average) { }
    
}