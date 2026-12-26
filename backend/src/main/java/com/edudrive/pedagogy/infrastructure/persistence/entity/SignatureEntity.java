package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name = "assessment_signatures")
public class SignatureEntity {
    @Id @Column(name = "assessment_id") public Long assessmentId;
    public byte[] png;
    @Column(name = "signed_at") public Instant signedAt;
}