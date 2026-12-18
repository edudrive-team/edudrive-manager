package com.edudrive.fleet.infrastructure.persistence.repository;

import com.edudrive.fleet.infrastructure.persistence.entity.FleetOutboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository for persistence queries used by the fleet module.
 */
public interface FleetOutboxJpaRepository extends JpaRepository<FleetOutboxEntity, UUID> {
    @Query(value = "select * from fleet_outbox where published_at is null and next_attempt_at <= :now order by occurred_at limit 50 for update skip locked", nativeQuery = true)
    List<FleetOutboxEntity> findDue(@Param("now") Instant now);
}
