package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.StudentDocument;
import com.edudrive.administration.domain.port.StudentDocuments;
import com.edudrive.administration.infrastructure.persistence.entity.StudentDocumentEntity;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaStudentDocuments implements StudentDocuments {
  private final SpringDataStudentDocumentRepository repository;
  private final EntityManager entities;

  public JpaStudentDocuments(SpringDataStudentDocumentRepository repository, EntityManager entities) {
    this.repository = repository;
    this.entities = entities;
  }

  @Override
  public List<StudentDocument> ofStudent(UUID studentId) {
    return repository.ofStudent(studentId).stream().map(StudentDocumentEntity::toDomain).toList();
  }

  @Override
  public long countOfStudent(UUID studentId) {
    return repository.countOfStudent(studentId);
  }

  @Override
  public Optional<StudentDocument> find(UUID id) {
    return repository.findById(id).map(StudentDocumentEntity::toDomain);
  }

  @Override
  public void create(StudentDocument document) {
    entities.persist(new StudentDocumentEntity(document));
    entities.flush();
  }

  @Override
  public boolean review(StudentDocument document, long expectedVersion) {
    var e = repository.lock(document.id()).orElseThrow();
    if (e.getVersion() != expectedVersion) return false;
    e.review(document);
    entities.flush();
    return true;
  }

  @Override
  public void delete(UUID id) {
    repository.deleteById(id);
    entities.flush();
  }
}
