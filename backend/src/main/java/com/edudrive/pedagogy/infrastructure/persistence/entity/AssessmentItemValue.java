package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Embeddable
public class AssessmentItemValue {
    @Column(name = "competency_id") public Long competencyId;
    @Column(name = "level") public int level;
    @Column(name = "item_comment") public String comment;
}