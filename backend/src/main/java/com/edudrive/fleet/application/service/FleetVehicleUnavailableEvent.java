package com.edudrive.fleet.application.service;

import java.time.Instant;
import java.util.UUID;

/**
 * Event data published by the fleet module so other modules can react without owning its state.
 */
public record FleetVehicleUnavailableEvent(UUID eventId, UUID vehicleId, UUID incidentId,
                                           UUID reportedBy, UUID lessonReference, String registration, String reason, Instant occurredAt,
                                           String idempotencyKey) {}
