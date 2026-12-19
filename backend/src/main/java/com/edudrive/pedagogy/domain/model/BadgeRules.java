package com.edudrive.pedagogy.domain.model;

import java.util.List;

public final class BadgeRules {
    private BadgeRules() { }

    public static final BadgeRule FIRST_LESSON = new BadgeRule() {
        @Override public String code() { return "FIRST_LESSON"; }
        @Override public boolean isEarned(StudentStats s) { return s.lessonsDone() >= 1; }
    };

    public static final BadgeRule TEN_HOURS = new BadgeRule() {
        @Override public String code() { return "TEN_HOURS"; }
        @Override public boolean isEarned(StudentStats s) { return s.hoursDone() >= 10; }
    };

    public static final BadgeRule PERFECT_MOCK_EXAM = new BadgeRule() {
        @Override public String code() { return "PERFECT_MOCK_EXAM"; }
        @Override public boolean isEarned(StudentStats s) { return s.hasPerfectMockExam(); }
    };

    public static final BadgeRule REGULAR_4_WEEKS = new BadgeRule() {
        @Override public String code() { return "REGULAR_4_WEEKS"; }
        @Override public boolean isEarned(StudentStats s) { return s.streakWeeks() >= 4; }
    };

    /** Catalogue des règles : pour ajouter un badge, créer la règle puis l'ajouter ici. */
    public static final List<BadgeRule> ALL =
        List.of(FIRST_LESSON, TEN_HOURS, PERFECT_MOCK_EXAM, REGULAR_4_WEEKS);
}