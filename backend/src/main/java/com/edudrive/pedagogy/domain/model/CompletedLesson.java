package com.edudrive.pedagogy.domain.model;

import java.time.Duration;
import java.time.Instant;

public record CompletedLesson(Long lessonId, Instant startedAt, Duration duration) { }