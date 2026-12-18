package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.InsuranceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.UUID;
/**
 * Spring Data repository for persistence queries used by the fleet module.
 */
public interface InsuranceJpaRepository extends JpaRepository<InsuranceEntity,UUID>{List<InsuranceEntity> findByVehicleIdOrderByValidUntilDesc(UUID vehicleId);}
