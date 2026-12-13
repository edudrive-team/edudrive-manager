package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.RepairEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface RepairJpaRepository extends JpaRepository<RepairEntity,UUID>{boolean existsByVehicleIdAndClosedAtIsNull(UUID vehicleId);java.util.List<RepairEntity> findByVehicleIdOrderByOpenedAtDesc(UUID vehicleId);}
