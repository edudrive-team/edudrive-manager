package com.edudrive.dashboard.infrastructure.persistence.repository;
import com.edudrive.dashboard.infrastructure.persistence.entity.ActivityProjectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
/** Accès à la persistance des projections d'activité pour le module M4. */
public interface ActivityProjectionJpaRepository extends JpaRepository<ActivityProjectionEntity,String>{}
