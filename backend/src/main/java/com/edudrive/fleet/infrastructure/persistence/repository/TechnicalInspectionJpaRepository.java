package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.TechnicalInspectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.UUID;
/** Accès à la persistance des contrôles techniques pour le module M4. */
public interface TechnicalInspectionJpaRepository extends JpaRepository<TechnicalInspectionEntity,UUID>{List<TechnicalInspectionEntity> findByVehicle_IdOrderByValidUntilDesc(UUID vehicleId);}
