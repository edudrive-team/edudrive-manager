package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;

/** Le compte créateur provient du JWT. */
public record AlertRequest(@NotBlank @Pattern(regexp="EMERGENCY|APPROACH|FLEET|REPORT") String alertType,
    UUID lessonReference, @NotBlank @Size(max=1200) String details,
    @DecimalMin("-90") @DecimalMax("90") Double latitude,
    @DecimalMin("-180") @DecimalMax("180") Double longitude) {}
