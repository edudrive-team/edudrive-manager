package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

import java.time.Instant;

public interface LessonLifecyclePort {
    void start(UUID lessonId, UUID instructorId, Instant at);   // M2 reste seul maître des transitions
    void stop(UUID lessonId, UUID instructorId, Instant at);
    void markAbsent(UUID lessonId, UUID instructorId, Instant at);
}