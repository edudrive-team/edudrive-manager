package com.edudrive.fleet.web.dto;

import java.util.List;
import java.util.UUID;

public record EligibilityResponse(UUID vehicleId, boolean eligible, List<String> reasons) {}
