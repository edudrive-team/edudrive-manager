package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.domain.model.VehicleStatus;import jakarta.validation.constraints.NotNull;
/** Données reçues pour un changement d'état du véhicule. */
public record StatusRequest(@NotNull VehicleStatus status){}
