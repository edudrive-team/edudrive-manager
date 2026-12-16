package com.edudrive.booking.web.dto;

import com.edudrive.booking.domain.model.*;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class BookingDtos {
  private BookingDtos() {}

  public record TypeInput(
      @NotBlank @Size(max = 120) String name,
      @NotBlank @Size(max = 30) String licenseCategory,
      @Min(30) @Max(90) @Schema(allowableValues = {"30", "60", "90"}) int durationMinutes) {}

  public record TypeView(UUID id, String name, String licenseCategory, int durationMinutes) {}

  public record BookingInput(
      @NotNull UUID lessonTypeId,
      @NotNull UUID studentId,
      @NotNull OffsetDateTime startTime,
      UUID instructorId,
      UUID vehicleId,
      boolean confirm,
      boolean allowOverdraft) {}

  public record ScheduleInput(
      @NotNull @PositiveOrZero Long expectedVersion,
      @NotNull OffsetDateTime startTime,
      @NotNull UUID instructorId,
      @NotNull UUID vehicleId) {}

  public record VersionInput(@NotNull @PositiveOrZero Long expectedVersion) {}

  public record FinancialInput(
      @NotNull @PositiveOrZero Long expectedVersion, boolean allowOverdraft) {}

  public record CancellationInput(
      @NotNull @PositiveOrZero Long expectedVersion, @NotNull ChangeRequest.Reason reason) {}

  public record AbsenceInput(@NotNull @PositiveOrZero Long expectedVersion, boolean justified) {}

  public record ChangeInput(
      @NotNull @PositiveOrZero Long expectedVersion,
      @NotNull ChangeRequest.Action action,
      OffsetDateTime proposedStart,
      UUID instructorId,
      UUID vehicleId,
      @NotNull ChangeRequest.Reason reason,
      @NotBlank @Size(max = 500) String explanation) {}

  public record DecisionInput(
      @NotNull Boolean accepted, @NotBlank @Size(max = 500) String reason) {}

  public record LessonView(
      UUID id,
      TypeView lessonType,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      LessonStatus status,
      UUID studentId,
      UUID instructorId,
      UUID vehicleId,
      OffsetDateTime actualStartTime,
      OffsetDateTime actualEndTime,
      long version) {}

  public record ChangeView(
      UUID id,
      UUID lessonId,
      UUID requestedBy,
      ChangeRequest.Action action,
      OffsetDateTime proposedStart,
      UUID instructorId,
      UUID vehicleId,
      ChangeRequest.Reason reason,
      String explanation,
      long lessonVersion,
      ChangeRequest.Status status,
      String decisionReason) {}
}
