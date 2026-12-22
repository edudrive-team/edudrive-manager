package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Conserve la description, la gravité et le suivi d'un incident de véhicule. */
@Entity
@Table(name = "fleet_incident")
public class VehicleIncidentEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @Column(name = "vehicle_id", insertable = false, updatable = false) private UUID vehicleId;
    @Column(nullable = false, length = 2000) private String description;
    @Column(name = "reported_at", nullable = false) private Instant reportedAt;
    @Column(name = "resolved_at") private Instant resolvedAt;
    @Column(name = "claimed_at") private Instant claimedAt;
    @Column(nullable = false, length = 16) private String severity = "MEDIUM";
    @Column(name = "reported_by") private UUID reportedBy;
    @Column(name = "lesson_reference") private UUID lessonReference;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100) private String idempotencyKey;
    protected VehicleIncidentEntity() {}
    public VehicleIncidentEntity(VehicleEntity vehicle, String description, Instant at, UUID reportedBy, UUID lessonReference, String key, String severity) {
        this.severity = severity == null ? "MEDIUM" : severity;
        this.vehicle = vehicle; this.vehicleId = vehicle.getId(); this.description = description; this.reportedAt = at; this.reportedBy = reportedBy; this.lessonReference = lessonReference; this.idempotencyKey = key;
    }
    public UUID getId() { return id; }
    public VehicleEntity getVehicle() { return vehicle; }
    public UUID getVehicleId() { return vehicleId; }
    public String getDescription() { return description; }
    public Instant getReportedAt() { return reportedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public UUID getReportedBy() { return reportedBy; }
    public UUID getLessonReference() { return lessonReference; }
    public String getSeverity() { return severity; }
    public String getStatus() { return resolvedAt != null ? "RESOLVED" : claimedAt != null ? "IN_PROGRESS" : "DECLARED"; }
    public void claim(Instant at) { if (resolvedAt == null && claimedAt == null) claimedAt = at; }
    public void resolve(Instant at) { resolvedAt = at; }
}
