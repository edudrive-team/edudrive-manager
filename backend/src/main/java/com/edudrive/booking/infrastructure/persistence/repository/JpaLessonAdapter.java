package com.edudrive.booking.infrastructure.persistence.repository;

import com.edudrive.booking.domain.model.Lesson;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.booking.infrastructure.persistence.LessonMapper;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaLessonAdapter implements LessonRepository {
  private final SpringDataLessonRepository repository;
  private final jakarta.persistence.EntityManager em;

  public JpaLessonAdapter(
      SpringDataLessonRepository repository, jakarta.persistence.EntityManager em) {
    this.repository = repository;
    this.em = em;
  }

  public Optional<Lesson> find(UUID id) {
    return repository.findById(id).map(LessonMapper::toDomain);
  }

  public Optional<Lesson> findForUpdate(UUID id) {
    return repository.findForUpdate(id).map(LessonMapper::toDomain);
  }

  public Lesson save(Lesson m) {
    var ref =
        em.getReference(
            com.edudrive.booking.infrastructure.persistence.entity.LessonTypeEntity.class,
            m.getLessonType().getId());
    return LessonMapper.toDomain(repository.saveAndFlush(LessonMapper.toEntity(m, ref)));
  }

  public List<Lesson> search(OffsetDateTime a, OffsetDateTime b, UUID s, UUID i, UUID v) {
    return repository.search(a, b, s, i, v).stream().map(LessonMapper::toDomain).toList();
  }

  public boolean hasRunningLesson(UUID s, UUID i, UUID v, UUID excluded) {
    return repository.hasRunning(s, i, v, excluded);
  }
}
