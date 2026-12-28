package com.edudrive.pedagogy.infrastructure.persistence.entity;

import jakarta.persistence.*;

@Entity @Table(name = "competencies")
public class CompetencyEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String code;
    public String label;
    @Column(name = "domain_code") public String domainCode;
    @Column(name = "domain_label") public String domainLabel;
}