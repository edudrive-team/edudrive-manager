// exams/domain/model/ReadinessScore.java : score de 0 à 100
package com.edudrive.exams.domain.model;

public final class ReadinessScore {
    private ReadinessScore() { }

    public record Weights(int competencies, int hours, int regularity, int mocks, int targetHours) { }

    public static int compute(double mastery, double hours, int streakWeeks,
                              double mockAverage, Weights w) {
        double total = w.competencies() + w.hours() + w.regularity() + w.mocks();
        double score = w.competencies() * clamp(mastery)
                + w.hours() * clamp(hours / w.targetHours())
                + w.regularity() * clamp(streakWeeks / 4.0)
                + w.mocks() * clamp(mockAverage / 100.0);
        return (int) Math.round(100 * score / total);
    }

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
}