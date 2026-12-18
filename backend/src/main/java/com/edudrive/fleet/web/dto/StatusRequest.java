package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.domain.model.VehicleStatus;import jakarta.validation.constraints.NotNull;
/**
 * Validated request data accepted by the fleet module's API.
 */
public record StatusRequest(@NotNull VehicleStatus status){}
