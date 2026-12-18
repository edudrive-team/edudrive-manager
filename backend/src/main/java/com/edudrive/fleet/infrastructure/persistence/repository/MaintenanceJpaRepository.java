package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.MaintenanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.UUID;
/**
 * Spring Data repository for persistence queries used by the fleet module.
 */
public interface MaintenanceJpaRepository extends JpaRepository<MaintenanceEntity,UUID>{
    List<MaintenanceEntity> findByVehicleIdOrderByCreatedAtDesc(UUID vehicleId);
    List<MaintenanceEntity> findByVehicleIdAndCompletedAtIsNull(UUID vehicleId);
}
