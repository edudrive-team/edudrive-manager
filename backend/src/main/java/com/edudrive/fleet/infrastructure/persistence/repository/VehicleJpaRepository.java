package com.edudrive.fleet.infrastructure.persistence.repository;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the fleet module.
 */
public interface VehicleJpaRepository extends JpaRepository<VehicleEntity, UUID> {
    boolean existsByRegistrationIgnoreCase(String registration);
}
