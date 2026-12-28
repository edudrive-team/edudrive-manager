package com.edudrive.fleet.infrastructure.persistence.entity;

import com.edudrive.fleet.domain.model.FuelType;
import com.edudrive.fleet.domain.model.VehicleStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Représente la fiche persistée d'un véhicule, son état et ses prochaines échéances. */
@Entity
@Table(name = "fleet_vehicle")
public class VehicleEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true, length = 20) private String registration;
    @Column(nullable = false, length = 80) private String make;
    @Column(nullable = false, length = 80) private String model;
    @Column(name = "manufacture_year", nullable = false) private int year;
    @Enumerated(EnumType.STRING) @Column(name = "fuel_type", nullable = false, length = 20) private FuelType fuelType;
    @Column(name = "license_category", nullable = false, length = 20) private String licenseCategory;
    @Column(name = "gearbox", nullable = false, length = 16) private String gearbox;
    @Column(name = "tank_capacity_liters", nullable = false, precision = 8, scale = 2) private java.math.BigDecimal tankCapacityLiters;
    @Column(name = "odometer_km", nullable = false) private int odometerKm;
    @Column(name = "maintenance_interval_km", nullable = false) private int maintenanceIntervalKm;
    @Column(name = "next_maintenance_at_km", nullable = false) private int nextMaintenanceAtKm;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private VehicleStatus status;
    @Column(name = "insurance_valid_from", nullable = false) private LocalDate insuranceValidFrom;
    @Column(name = "insurance_valid_until", nullable = false) private LocalDate insuranceValidUntil;
    @Column(name = "inspection_valid_until", nullable = false) private LocalDate inspectionValidUntil;
    @Column(name = "inspection_passed", nullable = false) private boolean inspectionPassed = true;
    public boolean isInspectionPassed() { return inspectionPassed; }
    public void setInspectionPassed(boolean value) { inspectionPassed = value; }
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected VehicleEntity() {}

    public VehicleEntity(String registration, String make, String model, int year, FuelType fuelType,
                         java.math.BigDecimal tankCapacityLiters, int odometerKm, int maintenanceIntervalKm,
                         LocalDate insuranceValidFrom, LocalDate insuranceValidUntil, LocalDate inspectionValidUntil, String licenseCategory, String gearbox) {
        this.licenseCategory = licenseCategory.trim().toUpperCase(java.util.Locale.ROOT);
        this.gearbox = gearbox;
        this.registration = registration.trim().toUpperCase(java.util.Locale.ROOT);
        this.make = make.trim(); this.model = model.trim(); this.year = year;
        this.fuelType = fuelType; this.tankCapacityLiters = tankCapacityLiters;
        this.odometerKm = odometerKm; this.maintenanceIntervalKm = maintenanceIntervalKm;
        this.nextMaintenanceAtKm = Math.addExact(odometerKm, maintenanceIntervalKm);
        this.status = VehicleStatus.AVAILABLE;
        this.insuranceValidFrom = insuranceValidFrom; this.insuranceValidUntil = insuranceValidUntil; this.inspectionValidUntil = inspectionValidUntil;
        this.createdAt = Instant.now(); this.updatedAt = this.createdAt;
    }

    public void setOdometerKm(int value) { odometerKm = value; updatedAt = Instant.now(); }
    public void setStatus(VehicleStatus value) { status = value; updatedAt = Instant.now(); }
    public void completeMaintenance() { nextMaintenanceAtKm = Math.addExact(odometerKm, maintenanceIntervalKm); updatedAt = Instant.now(); }
    public void setDocuments(LocalDate insuranceFrom, LocalDate insuranceUntil, LocalDate inspectionUntil) { insuranceValidFrom = insuranceFrom; insuranceValidUntil = insuranceUntil; inspectionValidUntil = inspectionUntil; updatedAt = Instant.now(); }
    public String getLicenseCategory() { return licenseCategory; }
    public String getGearbox() { return gearbox; }
    public UUID getId() { return id; }
    public String getRegistration() { return registration; }
    public String getMake() { return make; }
    public String getModel() { return model; }
    public int getYear() { return year; }
    public FuelType getFuelType() { return fuelType; }
    public java.math.BigDecimal getTankCapacityLiters() { return tankCapacityLiters; }
    public int getOdometerKm() { return odometerKm; }
    public int getMaintenanceIntervalKm() { return maintenanceIntervalKm; }
    public int getNextMaintenanceAtKm() { return nextMaintenanceAtKm; }
    public VehicleStatus getStatus() { return status; }
    public LocalDate getInsuranceValidFrom() { return insuranceValidFrom; }
    public LocalDate getInsuranceValidUntil() { return insuranceValidUntil; }
    public LocalDate getInspectionValidUntil() { return inspectionValidUntil; }
}
