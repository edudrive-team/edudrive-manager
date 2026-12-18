package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.domain.model.ReadingSource;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Validated request data accepted by the fleet module's API.
 */
public record ReadingRequest(@NotNull Instant recordedAt, @Min(0) int odometerKm,
                             @NotNull @DecimalMin("0.0") BigDecimal fuelLiters,
                             @NotNull ReadingSource source, @Size(max = 500) String note) {}
