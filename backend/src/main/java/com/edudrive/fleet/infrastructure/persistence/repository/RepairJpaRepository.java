package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.RepairEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
/**
 * Spring Data repository for persistence queries used by the fleet module.
 */
public interface RepairJpaRepository extends JpaRepository<RepairEntity,UUID>{boolean existsByVehicleIdAndClosedAtIsNull(UUID vehicleId);java.util.List<RepairEntity> findByVehicleIdOrderByOpenedAtDesc(UUID vehicleId);}
