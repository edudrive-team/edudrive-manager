package com.edudrive.dashboard.infrastructure.persistence.repository;
import com.edudrive.dashboard.infrastructure.persistence.entity.ActivityProjectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ActivityProjectionJpaRepository extends JpaRepository<ActivityProjectionEntity,String>{}
