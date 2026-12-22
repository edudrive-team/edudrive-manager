package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.RepairEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
/** Accès à la persistance des réparations des véhicules pour le module M4. */
public interface RepairJpaRepository extends JpaRepository<RepairEntity,UUID>{boolean existsByVehicleIdAndClosedAtIsNull(UUID vehicleId);java.util.List<RepairEntity> findByVehicleIdOrderByOpenedAtDesc(UUID vehicleId);}
