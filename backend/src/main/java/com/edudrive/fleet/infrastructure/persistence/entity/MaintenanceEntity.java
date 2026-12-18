package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA persistence model for the fleet module. Its fields map to stored database data.
 */
@Entity @Table(name = "fleet_maintenance")
public class MaintenanceEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @Column(name = "due_date") private LocalDate dueDate;
    @Column(name = "due_odometer_km") private Integer dueOdometerKm;
    @Column(nullable = false, length = 1000) private String description;
    @Column(name = "completed_at") private Instant completedAt;
    @Column(name = "completed_odometer_km") private Integer completedOdometerKm;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    protected MaintenanceEntity() {}
    public MaintenanceEntity(VehicleEntity vehicle, LocalDate dueDate, Integer dueOdometerKm, String description) {
        this.vehicle = vehicle; this.dueDate = dueDate; this.dueOdometerKm = dueOdometerKm; this.description = description;
    }
    public UUID getId() { return id; }
    public VehicleEntity getVehicle() { return vehicle; }
    public LocalDate getDueDate() { return dueDate; }
    public Integer getDueOdometerKm() { return dueOdometerKm; }
    public String getDescription() { return description; }
    public Instant getCompletedAt() { return completedAt; }
    public void complete(Instant at, int odometer) { completedAt = at; completedOdometerKm = odometer; }
}
