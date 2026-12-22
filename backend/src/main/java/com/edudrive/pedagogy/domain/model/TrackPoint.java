package com.edudrive.pedagogy.domain.model;

import java.time.Instant;

public record TrackPoint(double latitude, double longitude, Instant recordedAt) { }