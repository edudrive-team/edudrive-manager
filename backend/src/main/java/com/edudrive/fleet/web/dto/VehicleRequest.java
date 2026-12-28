package com.edudrive.fleet.web.dto;

import com.edudrive.fleet.domain.model.FuelType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Données reçues pour une fiche véhicule. */
public record VehicleRequest(
        @NotBlank @Size(max = 20) String registration,
        @NotBlank @Size(max = 80) String make,
        @NotBlank @Size(max = 80) String model,
        @Min(1950) @Max(2100) int year,
        @NotBlank @Size(max = 20) String licenseCategory,
        @NotBlank @Pattern(regexp = "MANUAL|AUTOMATIC") String gearbox,
        @NotNull FuelType fuelType,
        @NotNull @DecimalMin("0.01") BigDecimal tankCapacityLiters,
        @Min(0) int odometerKm,
        @Min(1) int maintenanceIntervalKm,
        @NotNull LocalDate insuranceValidFrom,
        @NotNull LocalDate insuranceValidUntil,
        @NotNull LocalDate inspectionValidUntil) {}
