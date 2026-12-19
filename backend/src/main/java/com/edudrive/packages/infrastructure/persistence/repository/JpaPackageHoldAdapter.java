package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.domain.model.PackageHold;
import com.edudrive.packages.domain.port.PackageHolds;
import com.edudrive.packages.infrastructure.persistence.entity.PackageHoldEntity;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaPackageHoldAdapter implements PackageHolds {
  private final SpringDataHoldRepository repository;
  private final EntityManager entities;

  public JpaPackageHoldAdapter(SpringDataHoldRepository repository, EntityManager entities) {
    this.repository = repository;
    this.entities = entities;
  }

  @Override
  public Optional<PackageHold> find(UUID lessonId) {
    return repository.findById(lessonId).map(PackageHoldEntity::toDomain);
  }

  @Override
  public void create(PackageHold hold) {
    entities.persist(new PackageHoldEntity(hold)); // persist : la clé est fournie
    entities.flush();
  }

  @Override
  public void close(PackageHold hold) {
    repository.findById(hold.lessonId()).orElseThrow().close(hold);
    entities.flush();
  }
}
