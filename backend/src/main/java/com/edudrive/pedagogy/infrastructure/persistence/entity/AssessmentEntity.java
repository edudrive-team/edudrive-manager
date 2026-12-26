package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity @Table(name = "assessments")
public class AssessmentEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(name = "lesson_id") public UUID lessonId;
    @Column(name = "student_id") public UUID studentId;
    @Column(name = "instructor_id") public UUID instructorId;
    @Column(name = "created_at") public Instant createdAt;
    @Column(name = "general_comment") public String comment;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "assessment_items", joinColumns = @JoinColumn(name = "assessment_id"))
    @OrderColumn(name = "item_order")
    public List<AssessmentItemValue> items = new ArrayList<>();
}