package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA persistence model for the fleet module. Its fields map to stored database data.
 */
@Entity @Table(name = "fleet_technical_inspection")
public class TechnicalInspectionEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @Column(name = "inspected_at", nullable = false) private LocalDate inspectedAt;
    @Column(name = "valid_until", nullable = false) private LocalDate validUntil;
    @Column(nullable = false, length = 20) private String result;
    @Column(name = "document_key", length = 500) private String documentKey;
    protected TechnicalInspectionEntity() {}
    public TechnicalInspectionEntity(VehicleEntity vehicle, LocalDate inspectedAt, LocalDate validUntil, String result, String documentKey) {
        this.vehicle=vehicle;this.inspectedAt=inspectedAt;this.validUntil=validUntil;this.result=result;this.documentKey=documentKey;
    }
    public UUID getId() { return id; }
    public VehicleEntity getVehicle() { return vehicle; }
    public LocalDate getInspectedAt(){return inspectedAt;} public String getDocumentKey(){return documentKey;}
    public LocalDate getValidUntil() { return validUntil; }
    public String getResult() { return result; }
}
