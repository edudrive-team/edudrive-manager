package com.edudrive.fleet.infrastructure.persistence.repository;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleReadingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

/** Accès à la persistance des relevés de flotte pour le module M4. */
public interface VehicleReadingJpaRepository extends JpaRepository<VehicleReadingEntity, UUID> {
    java.util.Optional<VehicleReadingEntity> findByLessonReference(UUID lesson);
    List<VehicleReadingEntity> findTop100ByVehicle_IdOrderByRecordedAtDesc(UUID vehicleId);
}
