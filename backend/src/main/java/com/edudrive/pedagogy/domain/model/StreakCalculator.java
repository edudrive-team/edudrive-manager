package com.edudrive.pedagogy.domain.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

public final class StreakCalculator {
    private StreakCalculator() { }

    /** Nombre de semaines consécutives (lundi-dimanche) avec au moins une leçon. */
    public static int currentStreak(Collection<LocalDate> lessonDates, LocalDate today) {
        Set<LocalDate> weeks = lessonDates.stream()
            .map(d -> d.with(DayOfWeek.MONDAY))
            .collect(Collectors.toSet());
        LocalDate week = today.with(DayOfWeek.MONDAY);
        if (!weeks.contains(week)) {
            week = week.minusWeeks(1);          // la semaine en cours n'est pas encore perdue
        }
        int streak = 0;
        while (weeks.contains(week)) {
            streak++;
            week = week.minusWeeks(1);
        }
        return streak;
    }
}