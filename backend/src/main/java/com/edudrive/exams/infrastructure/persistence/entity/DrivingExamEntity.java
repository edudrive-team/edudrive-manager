// entity/DrivingExamEntity.java : blanc de conduite (MOCK) et examen pratique (PRACTICAL)
package com.edudrive.exams.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name = "driving_exams")
public class DrivingExamEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String kind;
    @Column(name = "student_id") public UUID studentId;
    @Column(name = "author_id") public UUID authorId;
    @Column(name = "taken_on") public LocalDate takenOn;
    public boolean passed;
    @Column(name = "eliminatory_fault") public boolean eliminatoryFault;
    public String observations;
}