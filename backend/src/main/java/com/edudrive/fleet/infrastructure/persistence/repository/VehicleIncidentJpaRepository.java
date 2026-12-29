package com.edudrive.fleet.infrastructure.persistence.repository;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleIncidentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

/** Accès à la persistance des incidents des véhicules pour le module M4. */
public interface VehicleIncidentJpaRepository extends JpaRepository<VehicleIncidentEntity, UUID> {
    Optional<VehicleIncidentEntity> findByIdempotencyKey(String idempotencyKey);
    java.util.List<VehicleIncidentEntity> findByVehicle_IdOrderByReportedAtDesc(UUID vehicleId);
    boolean existsByVehicle_IdAndResolvedAtIsNull(UUID vehicleId);
}
