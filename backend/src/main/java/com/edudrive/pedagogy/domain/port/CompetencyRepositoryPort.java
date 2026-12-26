// CompetencyRepositoryPort.java (remplacer)
package com.edudrive.pedagogy.domain.port;
import com.edudrive.pedagogy.domain.model.Competency;
import java.util.*;
public interface CompetencyRepositoryPort {
    List<Competency> findAll();
    List<Competency> findAllByIds(Collection<Long> ids);
    Competency save(Competency competency);
}