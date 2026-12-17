package com.edudrive.booking.application.service;

import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LessonTypeService {
  private final LessonTypeRepository repository;
  private final IntegrationGateway integrations;

  public LessonTypeService(LessonTypeRepository r, IntegrationGateway i) {
    repository = r;
    integrations = i;
  }

  public LessonType create(UUID actor, String name, String category, int duration) {
    integrations.permit(actor, StudentAccess.Permission.MANAGE_TYPES, null, null);
    return repository.save(new LessonType(UUID.randomUUID(), name, category, duration));
  }

  public LessonType update(UUID actor, UUID id, String name, String category, int duration) {
    integrations.permit(actor, StudentAccess.Permission.MANAGE_TYPES, null, null);
    if (repository.find(id).isEmpty()) throw BookingException.missing("Type de leçon");
    return repository.save(new LessonType(id, name, category, duration));
  }

  @Transactional(readOnly = true)
  public List<LessonType> list(UUID actor) {
    integrations.permit(actor, StudentAccess.Permission.VIEW_TYPES, null, null);
    return repository.findAll();
  }

  public LessonType require(UUID id) {
    return repository.find(id).orElseThrow(() -> BookingException.missing("Type de leçon"));
  }
}
