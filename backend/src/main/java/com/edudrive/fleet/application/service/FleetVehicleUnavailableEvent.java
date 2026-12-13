package com.edudrive.fleet.application.service;

import java.time.Instant;
import java.util.UUID;

public record FleetVehicleUnavailableEvent(UUID eventId, UUID vehicleId, UUID incidentId,
                                           UUID reportedBy, UUID lessonReference, String registration, String reason, Instant occurredAt,
                                           String idempotencyKey) {}
