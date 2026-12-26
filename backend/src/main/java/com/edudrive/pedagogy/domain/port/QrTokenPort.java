package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

import java.time.Instant;

public interface QrTokenPort {
    String create(UUID lessonId, UUID studentId);
    boolean isValid(String token, UUID lessonId, UUID studentId, Instant at);
}