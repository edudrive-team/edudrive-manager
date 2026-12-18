package com.edudrive.fleet.web.dto;
import jakarta.validation.constraints.*; import java.time.LocalDate;
/**
 * Validated request data accepted by the fleet module's API.
 */
public record InsuranceRequest(@NotBlank @Size(max=120) String insurer,@NotBlank @Size(max=100) String policyNumber,@NotNull LocalDate validFrom,@NotNull LocalDate validUntil,@Size(max=500) String documentKey){}
