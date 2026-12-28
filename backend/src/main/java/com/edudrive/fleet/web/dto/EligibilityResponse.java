package com.edudrive.fleet.web.dto;

import java.util.List;
import java.util.UUID;

/** Données renvoyées pour l'aptitude d'un véhicule et les motifs d'indisponibilité. */
public record EligibilityResponse(UUID vehicleId, boolean eligible, List<String> reasons) {}
