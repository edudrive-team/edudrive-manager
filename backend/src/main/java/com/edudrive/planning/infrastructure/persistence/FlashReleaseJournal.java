package com.edudrive.planning.infrastructure.persistence;

import com.edudrive.booking.application.service.BookingPolicy;
import com.edudrive.booking.domain.model.*;
import com.edudrive.planning.domain.port.ReleasedSlots;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.*;

@Repository
public class FlashReleaseJournal implements ReleasedSlots {
  public record Released(UUID id) {}

  private final JdbcTemplate db;
  private final BookingPolicy policy;
  private final ApplicationEventPublisher events;

  public FlashReleaseJournal(
      JdbcTemplate db, BookingPolicy policy, ApplicationEventPublisher events) {
    this.db = db;
    this.policy = policy;
    this.events = events;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void record(UUID actor, Lesson lesson) {
    if (lesson.getStatus() != LessonStatus.CANCELLED
        || !policy.isLate(lesson)
        || !lesson.getStartTime().isAfter(policy.now())
        || lesson.getInstructorId() == null
        || lesson.getVehicleId() == null) return;
    UUID id = UUID.randomUUID();
    int count =
        db.update(
            "insert into planning_flash_releases values(?,?,?,?,'PENDING',null,null,?) on"
                + " conflict(lesson_id,lesson_version) do nothing",
            id,
            lesson.getId(),
            lesson.getVersion(),
            actor,
            policy.now());
    if (count == 1) events.publishEvent(new Released(id));
  }
}
