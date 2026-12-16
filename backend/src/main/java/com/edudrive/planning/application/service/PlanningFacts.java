package com.edudrive.planning.application.service;

import com.edudrive.booking.application.service.BookingPolicy;
import com.edudrive.planning.domain.model.AdvancedPlanning.Event;
import com.edudrive.planning.domain.port.AdvancedPlanningRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Le journal est durable ; l'abonné WebSocket ne voit que les transactions validées. */
@Component
public class PlanningFacts {
  private final AdvancedPlanningRepository repository;
  private final BookingPolicy policy;

  public PlanningFacts(AdvancedPlanningRepository repository, BookingPolicy policy) {
    this.repository = repository;
    this.policy = policy;
  }

  public void record(UUID entity, String type, long version, UUID student, UUID instructor) {
    recordWithId(UUID.randomUUID(), entity, type, version, student, instructor);
  }

  public void recordWithId(
      UUID eventId, UUID entity, String type, long version, UUID student, UUID instructor) {
    repository.event(new Event(eventId, entity, type, version, student, instructor, policy.now()));
  }
}
