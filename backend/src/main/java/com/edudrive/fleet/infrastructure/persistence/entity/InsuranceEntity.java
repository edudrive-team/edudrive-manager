package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA persistence model for the fleet module. Its fields map to stored database data.
 */
@Entity @Table(name = "fleet_insurance")
public class InsuranceEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "vehicle_id") private VehicleEntity vehicle;
    @Column(nullable = false, length = 120) private String insurer;
    @Column(name = "policy_number", nullable = false, length = 100) private String policyNumber;
    @Column(name = "valid_from", nullable = false) private LocalDate validFrom;
    @Column(name = "valid_until", nullable = false) private LocalDate validUntil;
    @Column(name = "document_key", length = 500) private String documentKey;
    protected InsuranceEntity() {}
    public InsuranceEntity(VehicleEntity vehicle, String insurer, String policyNumber, LocalDate validFrom, LocalDate validUntil, String documentKey) {
        this.vehicle=vehicle;this.insurer=insurer;this.policyNumber=policyNumber;this.validFrom=validFrom;this.validUntil=validUntil;this.documentKey=documentKey;
    }
    public UUID getId() { return id; }
    public VehicleEntity getVehicle() { return vehicle; }
    public String getInsurer(){return insurer;} public String getPolicyNumber(){return policyNumber;}
    public LocalDate getValidFrom(){return validFrom;} public String getDocumentKey(){return documentKey;}
    public LocalDate getValidUntil() { return validUntil; }
}
