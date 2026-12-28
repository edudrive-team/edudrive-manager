// entity/MockExamEntity.java
package com.edudrive.exams.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;

@Entity @Table(name = "mock_exams")
public class MockExamEntity {
    @Id public UUID id;
    @Column(name = "student_id") public UUID studentId;
    public String mode;
    @Column(name = "started_at") public Instant startedAt;
    @Column(name = "expires_at") public Instant expiresAt;
    @Column(name = "submitted_at") public Instant submittedAt;
    @Column(name = "score_percent") public Integer scorePercent;
    public Boolean passed;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mock_exam_answers", joinColumns = @JoinColumn(name = "mock_exam_id"))
    @OrderColumn(name = "item_order")
    public List<AnswerValue> answers = new ArrayList<>();
}