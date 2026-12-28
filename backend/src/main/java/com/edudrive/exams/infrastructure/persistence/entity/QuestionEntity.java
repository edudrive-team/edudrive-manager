// entity/QuestionEntity.java
package com.edudrive.exams.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.util.*;

@Entity @Table(name = "questions")
public class QuestionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String theme;
    public int difficulty;
    public String statement;
    @Column(name = "image_url") public String imageUrl;
    public String explanation;
    @Column(name = "correct_index") public int correctIndex;
    public boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "question_choices", joinColumns = @JoinColumn(name = "question_id"))
    @OrderColumn(name = "item_order")
    @Column(name = "label")
    public List<String> choices = new ArrayList<>();
}