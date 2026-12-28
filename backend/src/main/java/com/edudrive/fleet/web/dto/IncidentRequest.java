package com.edudrive.fleet.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Données reçues pour un incident de véhicule. */
public record IncidentRequest(@NotBlank @Size(max = 2000) String description,
                              java.util.UUID lessonReference,
                              @jakarta.validation.constraints.Pattern(regexp="LOW|MEDIUM|HIGH") String severity) {}
