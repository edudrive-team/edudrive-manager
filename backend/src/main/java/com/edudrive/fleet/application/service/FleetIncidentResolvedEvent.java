package com.edudrive.fleet.application.service;
import java.time.Instant;import java.util.UUID;
/**
 * Event data published by the fleet module so other modules can react without owning its state.
 */
public record FleetIncidentResolvedEvent(UUID eventId,UUID vehicleId,UUID incidentId,String registration,
                                         String vehicleStatus,Instant occurredAt,String idempotencyKey){}
