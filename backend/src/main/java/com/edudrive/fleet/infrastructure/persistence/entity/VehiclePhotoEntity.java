package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the fleet module. Its fields map to stored database data.
 */
@Entity @Table(name = "fleet_vehicle_photo")
public class VehiclePhotoEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "incident_id") private VehicleIncidentEntity incident;
    @Column(name = "storage_key", nullable = false, length = 500) private String storageKey;
    @Column(name = "content_type", nullable = false, length = 80) private String contentType;
    @Column(name = "uploaded_at", nullable = false) private Instant uploadedAt = Instant.now();
    protected VehiclePhotoEntity() {}
    public VehiclePhotoEntity(VehicleEntity vehicle, VehicleIncidentEntity incident, String key, String type) { this.vehicle=vehicle;this.incident=incident;this.storageKey=key;this.contentType=type; }
    public UUID getId() { return id; }
    public String getStorageKey() { return storageKey; }
    public String getContentType() { return contentType; }
}
