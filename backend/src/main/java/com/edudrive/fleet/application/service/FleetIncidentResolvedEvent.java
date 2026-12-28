package com.edudrive.fleet.application.service;
import java.time.Instant;import java.util.UUID;
/** Fait publié après la résolution d'un incident de flotte. */
public record FleetIncidentResolvedEvent(UUID eventId,UUID vehicleId,UUID incidentId,String registration,
                                         String vehicleStatus,Instant occurredAt,String idempotencyKey){}
