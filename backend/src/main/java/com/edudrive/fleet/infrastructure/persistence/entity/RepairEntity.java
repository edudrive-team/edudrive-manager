package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the fleet module. Its fields map to stored database data.
 */
@Entity @Table(name = "fleet_repair")
public class RepairEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "incident_id") private VehicleIncidentEntity incident;
    @Column(nullable = false, length = 1200) private String description;
    @Column(name = "opened_at", nullable = false) private Instant openedAt = Instant.now();
    @Column(name = "closed_at") private Instant closedAt;
    @Column(name = "cost_amount", precision = 10, scale = 2) private java.math.BigDecimal costAmount;
    protected RepairEntity() {}
    public RepairEntity(VehicleEntity vehicle, VehicleIncidentEntity incident, String description) { this.vehicle=vehicle;this.incident=incident;this.description=description; }
    public UUID getId() { return id; }
    public String getDescription() { return description; }
    public Instant getOpenedAt() { return openedAt; }
    public Instant getClosedAt() { return closedAt; }
    public UUID getVehicleId() { return vehicle.getId(); }
    public java.math.BigDecimal getCostAmount(){return costAmount;}
    public void close(Instant at, java.math.BigDecimal cost) { closedAt=at;costAmount=cost; }
}
