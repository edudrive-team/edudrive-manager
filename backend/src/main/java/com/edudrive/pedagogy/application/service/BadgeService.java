package com.edudrive.pedagogy.application.service;

import java.util.UUID;

import com.edudrive.pedagogy.domain.model.*;
import com.edudrive.pedagogy.domain.port.LessonReadPort;
import com.edudrive.pedagogy.domain.port.MockExamPort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class BadgeService {

    private final LessonReadPort lessons;
    private final MockExamPort mockExams;
    private final Clock clock;

    public BadgeService(LessonReadPort lessons, MockExamPort mockExams, Clock clock) {
        this.lessons = lessons;
        this.mockExams = mockExams;
        this.clock = clock;
    }

    public StudentStats stats(UUID studentId) {
        List<CompletedLesson> done = lessons.findCompletedLessons(studentId);

        double hours = done.stream().mapToLong(l -> l.duration().toMinutes()).sum() / 60.0;

        List<LocalDate> dates = done.stream()
                .map(l -> LocalDate.ofInstant(l.startedAt(), clock.getZone()))
                .toList();

        int streak = StreakCalculator.currentStreak(dates, LocalDate.now(clock));

        return new StudentStats(done.size(), hours, streak,
                mockExams.hasPerfectMockExam(studentId));
    }

    public List<String> earnedBadges(UUID studentId) {
        StudentStats stats = stats(studentId);
        return BadgeRules.ALL.stream()
                .filter(rule -> rule.isEarned(stats))
                .map(BadgeRule::code)
                .toList();
    }
}