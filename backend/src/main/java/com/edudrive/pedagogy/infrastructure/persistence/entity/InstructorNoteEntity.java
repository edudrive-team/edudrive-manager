package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "instructor_notes")
public class InstructorNoteEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "student_id") public UUID studentId;
    @Column(name = "instructor_id") public UUID instructorId;
    public String content;
    @Column(name = "created_at") public Instant createdAt;
}