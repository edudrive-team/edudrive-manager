package com.edudrive.pedagogy.domain.port;

import com.edudrive.pedagogy.domain.model.Competency;

import java.util.Collection;
import java.util.List;

public interface CompetencyRepositoryPort {

    List<Competency> findAll();

    List<Competency> findAllByIds(Collection<Long> ids);
}