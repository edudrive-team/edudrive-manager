// CompetencyAdapter.java
package com.edudrive.pedagogy.infrastructure.persistence;

import com.edudrive.pedagogy.domain.model.Competency;
import com.edudrive.pedagogy.domain.port.CompetencyRepositoryPort;
import com.edudrive.pedagogy.infrastructure.persistence.entity.CompetencyEntity;
import com.edudrive.pedagogy.infrastructure.persistence.repository.CompetencyJpaRepository;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class CompetencyAdapter implements CompetencyRepositoryPort {
    private final CompetencyJpaRepository repo;
    public CompetencyAdapter(CompetencyJpaRepository repo) { this.repo = repo; }

    public List<Competency> findAll() { return repo.findAll().stream().map(this::toDomain).toList(); }

    public List<Competency> findAllByIds(Collection<Long> ids) {
        return repo.findAllById(ids).stream().map(this::toDomain).toList();
    }

    public Competency save(Competency c) {
        CompetencyEntity e = new CompetencyEntity();
        e.id = c.id();
        e.code = c.code();
        e.label = c.label();
        e.domainCode = c.domainCode();
        e.domainLabel = c.domainLabel();
        return toDomain(repo.save(e));
    }

    private Competency toDomain(CompetencyEntity e) {
        return new Competency(e.id, e.code, e.label, e.domainCode, e.domainLabel);
    }
}