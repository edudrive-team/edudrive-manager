package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity @Table(name = "gps_consents")
public class GpsConsentEntity {
    @Id @Column(name = "lesson_id") public UUID lessonId;
    public boolean granted;
}