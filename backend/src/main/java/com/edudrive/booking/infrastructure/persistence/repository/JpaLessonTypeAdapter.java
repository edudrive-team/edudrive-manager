package com.edudrive.booking.infrastructure.persistence.repository;

import com.edudrive.booking.domain.model.LessonType;
import com.edudrive.booking.domain.port.LessonTypeRepository;
import com.edudrive.booking.infrastructure.persistence.LessonTypeMapper;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaLessonTypeAdapter implements LessonTypeRepository {
  private final SpringDataLessonTypeRepository repository;

  public JpaLessonTypeAdapter(SpringDataLessonTypeRepository repository) {
    this.repository = repository;
  }

  public Optional<LessonType> find(UUID id) {
    return repository.findById(id).map(LessonTypeMapper::toDomain);
  }

  public LessonType save(LessonType m) {
    return LessonTypeMapper.toDomain(repository.saveAndFlush(LessonTypeMapper.toEntity(m)));
  }

  public List<LessonType> findAll() {
    return repository.findAll().stream().map(LessonTypeMapper::toDomain).toList();
  }
}
