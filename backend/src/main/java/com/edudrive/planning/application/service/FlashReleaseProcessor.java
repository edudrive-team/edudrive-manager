package com.edudrive.planning.application.service;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.planning.application.service.WaitlistService.FlashInput;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class FlashReleaseProcessor {
  private final JdbcTemplate db;
  private final LessonRepository lessons;
  private final WaitlistService waitlist;
  private final LessonTypeService types;
  private final BookingPolicy policy;

  public FlashReleaseProcessor(
      JdbcTemplate d, LessonRepository l, WaitlistService w, LessonTypeService t, BookingPolicy p) {
    db = d;
    lessons = l;
    waitlist = w;
    types = t;
    policy = p;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void process(UUID id) {
    var rows =
        db.query(
            "select lesson_id,actor_id from planning_flash_releases where id=? and status='PENDING'"
                + " and retry_at<=? for update skip locked",
            (r, n) -> new UUID[] {r.getObject(1, UUID.class), r.getObject(2, UUID.class)},
            id,
            policy.now());
    if (rows.isEmpty()) return;
    var row = rows.get(0);
    var lesson = lessons.find(row[0]).orElseThrow();
    if (!lesson.getStartTime().isAfter(policy.now())
        || lesson.getStatus() != LessonStatus.CANCELLED
        || types.require(lesson.getLessonType().getId()).getDurationMinutes()
            != lesson.getLessonType().getDurationMinutes()) {
      skip(id, "SLOT_CHANGED_OR_EXPIRED");
      return;
    }
    var flash =
        waitlist.publish(
            row[1],
            id,
            new FlashInput(
                lesson.getLessonType().getId(),
                lesson.getInstructorId(),
                lesson.getVehicleId(),
                lesson.getStartTime()));
    db.update(
        "update planning_flash_releases set status='PUBLISHED',flash_id=?,last_error=null where"
            + " id=?",
        flash.id(),
        id);
  }

  private void skip(UUID id, String reason) {
    db.update(
        "update planning_flash_releases set status='SKIPPED',last_error=? where id=?", reason, id);
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void failure(UUID id, String code) {
    if (Set.of(
            "NO_CANDIDATE",
            "FLASH_DISABLED",
            "INSTRUCTOR_UNAVAILABLE",
            "RESOURCE_BUSY",
            "VEHICLE_UNAVAILABLE")
        .contains(code)) skip(id, code);
    else
      db.update(
          "update planning_flash_releases set last_error=?,retry_at=? where id=? and"
              + " status='PENDING'",
          code,
          policy.now().plusMinutes(1),
          id);
  }

  @Transactional(readOnly = true)
  public List<UUID> pending() {
    return db.query(
        "select id from planning_flash_releases where status='PENDING' and retry_at<=? order by"
            + " retry_at,id limit 20",
        (r, n) -> r.getObject(1, UUID.class),
        policy.now());
  }
}
