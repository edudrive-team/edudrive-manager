package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "lesson_tracks")
public class TrackPointEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "lesson_id") public UUID lessonId;
    public double latitude;
    public double longitude;
    @Column(name = "recorded_at") public Instant recordedAt;
}