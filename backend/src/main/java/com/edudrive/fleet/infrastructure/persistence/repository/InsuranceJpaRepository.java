package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.InsuranceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.UUID;
/** Accès à la persistance des assurances des véhicules pour le module M4. */
public interface InsuranceJpaRepository extends JpaRepository<InsuranceEntity,UUID>{List<InsuranceEntity> findByVehicle_IdOrderByValidUntilDesc(UUID vehicleId);}
