package com.edudrive.fleet.web.dto;
import jakarta.validation.constraints.NotBlank;import jakarta.validation.constraints.Size;import java.util.UUID;
/**
 * Validated request data accepted by the fleet module's API.
 */
public record RepairRequest(UUID incidentId,@NotBlank @Size(max=1200) String description){}
