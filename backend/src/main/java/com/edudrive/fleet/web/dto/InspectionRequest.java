package com.edudrive.fleet.web.dto;
import jakarta.validation.constraints.*; import java.time.LocalDate;
/** Données reçues pour un contrôle technique. */
public record InspectionRequest(@NotNull LocalDate inspectedAt,@NotNull LocalDate validUntil,@NotBlank @Pattern(regexp="PASSED|FAILED|CONDITIONAL") String result,@Size(max=500) String documentKey){}
