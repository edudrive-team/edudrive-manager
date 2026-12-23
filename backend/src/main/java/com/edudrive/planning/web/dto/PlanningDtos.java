package com.edudrive.planning.web.dto;

import com.edudrive.planning.domain.model.InstructorPeriod;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class PlanningDtos {
  private PlanningDtos() {}

  public record PeriodInput(
      @NotNull UUID instructorId,
      @NotNull OffsetDateTime startTime,
      @NotNull OffsetDateTime endTime,
      @Size(max = 500) String reason) {}

  public record PeriodUpdate(
      @NotNull OffsetDateTime startTime,
      @NotNull OffsetDateTime endTime,
      @Size(max = 500) String reason) {}

  public record LeaveDecision(@NotNull Boolean accepted) {}

  public record PeriodView(
      UUID id,
      UUID instructorId,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      InstructorPeriod.Kind kind,
      InstructorPeriod.Status status,
      String reason) {
    public static PeriodView from(InstructorPeriod p) {
      return new PeriodView(
          p.id(), p.instructorId(), p.startTime(), p.endTime(), p.kind(), p.status(), p.reason());
    }
  }
}
