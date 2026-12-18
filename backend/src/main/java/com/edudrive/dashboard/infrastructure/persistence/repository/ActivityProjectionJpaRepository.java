package com.edudrive.dashboard.infrastructure.persistence.repository;
import com.edudrive.dashboard.infrastructure.persistence.entity.ActivityProjectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
/**
 * Spring Data repository for persistence queries used by the dashboard module.
 */
public interface ActivityProjectionJpaRepository extends JpaRepository<ActivityProjectionEntity,String>{}
