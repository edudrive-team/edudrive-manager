// entity/AnswerValue.java
package com.edudrive.exams.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Embeddable
public class AnswerValue {
    @Column(name = "question_id") public Long questionId;
    @Column(name = "chosen_index") public Integer chosenIndex;
}