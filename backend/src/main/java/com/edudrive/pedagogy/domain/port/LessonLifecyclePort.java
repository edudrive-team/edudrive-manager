package com.edudrive.pedagogy.domain.port;

import java.time.Instant;

public interface LessonLifecyclePort {
    void start(Long lessonId, Long instructorId, Instant at);   // M2 reste seul maître des transitions
    void stop(Long lessonId, Long instructorId, Instant at);
    void markAbsent(Long lessonId, Long instructorId, Instant at);
}