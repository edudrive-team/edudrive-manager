package com.edudrive.fleet.web.dto;
import jakarta.validation.constraints.NotBlank;import jakarta.validation.constraints.Size;import java.util.UUID;
/** Données reçues pour une réparation de véhicule. */
public record RepairRequest(UUID incidentId,@NotBlank @Size(max=1200) String description){}
