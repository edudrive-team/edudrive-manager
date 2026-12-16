package com.edudrive.planning.infrastructure.persistence.repository;

import com.edudrive.planning.domain.model.InstructorPeriod;
import com.edudrive.planning.domain.port.InstructorPeriodRepository;
import com.edudrive.planning.infrastructure.persistence.InstructorPeriodMapper;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaInstructorPeriodAdapter implements InstructorPeriodRepository {
  private final SpringDataInstructorPeriodRepository repository;

  public JpaInstructorPeriodAdapter(SpringDataInstructorPeriodRepository repository) {
    this.repository = repository;
  }

  public Optional<InstructorPeriod> find(UUID id) {
    return repository.findById(id).map(InstructorPeriodMapper::toDomain);
  }

  public Optional<InstructorPeriod> findForUpdate(UUID id) {
    return repository.findForUpdate(id).map(InstructorPeriodMapper::toDomain);
  }

  public InstructorPeriod save(InstructorPeriod m) {
    return InstructorPeriodMapper.toDomain(
        repository.saveAndFlush(InstructorPeriodMapper.toEntity(m)));
  }

  public List<InstructorPeriod> search(OffsetDateTime a, OffsetDateTime b, UUID i) {
    return repository.search(a, b, i).stream().map(InstructorPeriodMapper::toDomain).toList();
  }
}
