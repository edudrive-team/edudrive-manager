package com.edudrive.pedagogy.domain.port;

import java.time.Instant;

public interface QrTokenPort {
    String create(Long lessonId, Long studentId);
    boolean isValid(String token, Long lessonId, Long studentId, Instant at);
}