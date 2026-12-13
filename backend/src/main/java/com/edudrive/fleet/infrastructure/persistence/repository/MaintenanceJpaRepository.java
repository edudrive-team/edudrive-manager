package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.MaintenanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.UUID;
public interface MaintenanceJpaRepository extends JpaRepository<MaintenanceEntity,UUID>{
    List<MaintenanceEntity> findByVehicleIdOrderByCreatedAtDesc(UUID vehicleId);
    List<MaintenanceEntity> findByVehicleIdAndCompletedAtIsNull(UUID vehicleId);
}
