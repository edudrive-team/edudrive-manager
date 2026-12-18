package com.edudrive.fleet.infrastructure.persistence.repository;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleReadingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the fleet module.
 */
public interface VehicleReadingJpaRepository extends JpaRepository<VehicleReadingEntity, UUID> {
    List<VehicleReadingEntity> findTop100ByVehicleIdOrderByRecordedAtDesc(UUID vehicleId);
}
