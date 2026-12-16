package com.edudrive.booking.infrastructure.persistence.repository;

import com.edudrive.booking.domain.model.ChangeRequest;
import com.edudrive.booking.domain.port.ChangeRequestRepository;
import com.edudrive.booking.infrastructure.persistence.ChangeRequestMapper;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaChangeRequestAdapter implements ChangeRequestRepository {
  private final SpringDataChangeRequestRepository repository;

  public JpaChangeRequestAdapter(SpringDataChangeRequestRepository repository) {
    this.repository = repository;
  }

  public Optional<ChangeRequest> find(UUID id) {
    return repository.findById(id).map(ChangeRequestMapper::toDomain);
  }

  public Optional<ChangeRequest> findForUpdate(UUID id) {
    return repository.findForUpdate(id).map(ChangeRequestMapper::toDomain);
  }

  public ChangeRequest save(ChangeRequest m) {
    return ChangeRequestMapper.toDomain(repository.saveAndFlush(ChangeRequestMapper.toEntity(m)));
  }

  public List<ChangeRequest> findPending() {
    return repository.findByStatus(ChangeRequest.Status.PENDING).stream()
        .map(ChangeRequestMapper::toDomain)
        .toList();
  }
}
