package com.edudrive.pedagogy.infrastructure.adapter;

import com.edudrive.booking.application.service.BookingService;
import com.edudrive.booking.domain.model.Lesson;
import com.edudrive.booking.domain.model.LessonStatus;
import com.edudrive.booking.domain.port.LessonLifecycle;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.pedagogy.domain.model.CompletedLesson;
import com.edudrive.pedagogy.domain.port.LessonLifecyclePort;
import com.edudrive.pedagogy.domain.port.LessonReadPort;
import com.edudrive.users.domain.port.StudentProfiles;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class PedagogyLessonAdapter implements LessonReadPort, LessonLifecyclePort {
    private static final OffsetDateTime FROM = OffsetDateTime.parse("2000-01-01T00:00:00Z");
    private static final OffsetDateTime TO = OffsetDateTime.parse("2100-01-01T00:00:00Z");

    private final LessonRepository lessons;
    private final LessonLifecycle lifecycle;
    private final BookingService booking;
    private final StudentProfiles profiles;

    public PedagogyLessonAdapter(LessonRepository lessons, LessonLifecycle lifecycle,
                                 BookingService booking, StudentProfiles profiles) {
        this.lessons = lessons;
        this.lifecycle = lifecycle;
        this.booking = booking;
        this.profiles = profiles;
    }

    public boolean lessonBelongsTo(UUID lessonId, UUID instructorId, UUID studentId) {
        return lessons.find(lessonId)
                .filter(l -> studentId.equals(l.getStudentId())
                        && instructorId.equals(l.getInstructorId()))
                .isPresent();
    }

    public boolean lessonBelongsToStudent(UUID lessonId, UUID studentId) {
        return lessons.find(lessonId)
                .filter(l -> studentId.equals(l.getStudentId()))
                .isPresent();
    }

    public boolean instructorFollows(UUID instructorId, UUID studentId) {
        boolean referent = profiles.find(studentId)
                .map(p -> instructorId.equals(p.referentInstructorId()))
                .orElse(false);
        return referent || lessons.search(FROM, TO, studentId, instructorId, null).stream()
                .anyMatch(l -> l.getStatus() != LessonStatus.CANCELLED);
    }

    public List<CompletedLesson> findCompletedLessons(UUID studentId) {
        return lessons.search(FROM, TO, studentId, null, null).stream()
                .filter(l -> l.getStatus() == LessonStatus.COMPLETED)
                .map(l -> new CompletedLesson(l.getId(),
                        l.getActualStartTime().toInstant(),
                        Duration.between(l.getActualStartTime(), l.getActualEndTime())))
                .toList();
    }

    public void start(UUID lessonId, UUID instructorId, Instant at) {
        Lesson l = lifecycle.find(instructorId, lessonId);
        if (l.getStatus() == LessonStatus.IN_PROGRESS || l.getStatus() == LessonStatus.COMPLETED) return;
        lifecycle.start(instructorId, key("start", lessonId), lessonId, l.getVersion());
    }

    public void stop(UUID lessonId, UUID instructorId, Instant at) {
        Lesson l = lifecycle.find(instructorId, lessonId);
        if (l.getStatus() == LessonStatus.COMPLETED) return;
        lifecycle.complete(instructorId, key("stop", lessonId), lessonId, l.getVersion(), false);
    }

    public void markAbsent(UUID lessonId, UUID instructorId, Instant at) {
        Lesson l = lifecycle.find(instructorId, lessonId);
        if (l.getStatus() == LessonStatus.ABSENT) return;
        booking.absent(instructorId, key("absent", lessonId), lessonId, l.getVersion(), false);
    }

    private static UUID key(String action, UUID lessonId) {
        return UUID.nameUUIDFromBytes(("m3:" + action + ":" + lessonId)
                .getBytes(StandardCharsets.UTF_8));
    }
}