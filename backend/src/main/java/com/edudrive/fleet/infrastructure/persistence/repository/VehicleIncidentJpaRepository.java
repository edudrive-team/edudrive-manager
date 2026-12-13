package com.edudrive.fleet.infrastructure.persistence.repository;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleIncidentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface VehicleIncidentJpaRepository extends JpaRepository<VehicleIncidentEntity, UUID> {
    Optional<VehicleIncidentEntity> findByIdempotencyKey(String idempotencyKey);
    java.util.List<VehicleIncidentEntity> findByVehicleIdOrderByReportedAtDesc(UUID vehicleId);
    boolean existsByVehicleIdAndResolvedAtIsNull(UUID vehicleId);
}
