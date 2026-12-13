package com.edudrive.fleet.infrastructure.persistence.repository;
import com.edudrive.fleet.infrastructure.persistence.entity.VehiclePhotoEntity;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.UUID;
public interface VehiclePhotoJpaRepository extends JpaRepository<VehiclePhotoEntity,UUID>{}
