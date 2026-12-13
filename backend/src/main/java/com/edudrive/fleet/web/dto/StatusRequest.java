package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.domain.model.VehicleStatus;import jakarta.validation.constraints.NotNull;
public record StatusRequest(@NotNull VehicleStatus status){}
