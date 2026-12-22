package com.edudrive.fleet.infrastructure.persistence.entity;

import com.edudrive.fleet.domain.model.ReadingSource;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Conserve un relevé daté du kilométrage et du carburant. */
@Entity
@Table(name = "fleet_vehicle_reading")
public class VehicleReadingEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @Column(name = "vehicle_id", insertable = false, updatable = false) private UUID vehicleId;
    @Column(name = "recorded_at", nullable = false) private Instant recordedAt;
    @Column(name = "odometer_km", nullable = false) private int odometerKm;
    @Column(name = "fuel_liters", nullable = false, precision = 8, scale = 2) private BigDecimal fuelLiters;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private ReadingSource source;
    @Column(length = 500) private String note;
    @Column(name = "lesson_reference", unique = true) private UUID lessonReference;
    public void attachLesson(UUID lesson) { this.lessonReference = lesson; }
    protected VehicleReadingEntity() {}
    public VehicleReadingEntity(VehicleEntity vehicle, Instant recordedAt, int odometerKm, BigDecimal fuelLiters, ReadingSource source, String note) {
        this.vehicle = vehicle; this.vehicleId = vehicle.getId(); this.recordedAt = recordedAt; this.odometerKm = odometerKm; this.fuelLiters = fuelLiters; this.source = source; this.note = note;
    }
    public UUID getId() { return id; }
    public UUID getVehicleId() { return vehicleId; }
    public Instant getRecordedAt() { return recordedAt; }
    public int getOdometerKm() { return odometerKm; }
    public BigDecimal getFuelLiters() { return fuelLiters; }
    public ReadingSource getSource() { return source; }
    public String getNote() { return note; }
}
