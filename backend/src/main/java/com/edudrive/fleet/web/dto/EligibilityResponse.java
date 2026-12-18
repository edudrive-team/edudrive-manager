package com.edudrive.fleet.web.dto;

import java.util.List;
import java.util.UUID;

/**
 * Response data returned by the fleet module's API.
 */
public record EligibilityResponse(UUID vehicleId, boolean eligible, List<String> reasons) {}
