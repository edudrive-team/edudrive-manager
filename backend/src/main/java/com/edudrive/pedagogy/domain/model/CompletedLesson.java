package com.edudrive.pedagogy.domain.model;

import java.util.UUID;

import java.time.Duration;
import java.time.Instant;

public record CompletedLesson(UUID lessonId, Instant startedAt, Duration duration) { }