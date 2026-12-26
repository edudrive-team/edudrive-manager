package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "lesson_qr_tokens")
public class QrTokenEntity {
    @Id @Column(name = "token_hash") public String tokenHash;
    @Column(name = "lesson_id") public UUID lessonId;
    @Column(name = "student_id") public UUID studentId;
    @Column(name = "created_at") public Instant createdAt;
    @Column(name = "expires_at") public Instant expiresAt;
}