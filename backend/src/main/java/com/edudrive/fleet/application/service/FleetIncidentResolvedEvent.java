package com.edudrive.fleet.application.service;
import java.time.Instant;import java.util.UUID;
public record FleetIncidentResolvedEvent(UUID eventId,UUID vehicleId,UUID incidentId,String registration,
                                         String vehicleStatus,Instant occurredAt,String idempotencyKey){}
