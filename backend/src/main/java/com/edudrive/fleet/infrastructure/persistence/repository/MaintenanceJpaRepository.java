package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.MaintenanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.UUID;
/** Accès à la persistance des entretiens des véhicules pour le module M4. */
public interface MaintenanceJpaRepository extends JpaRepository<MaintenanceEntity,UUID>{
    List<MaintenanceEntity> findByVehicle_IdOrderByCreatedAtDesc(UUID vehicleId);
    List<MaintenanceEntity> findByVehicle_IdAndCompletedAtIsNull(UUID vehicleId);
}
