package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.infrastructure.persistence.entity.RepairEntity;import java.math.BigDecimal;import java.time.Instant;import java.util.UUID;
/**
 * Response data returned by the fleet module's API.
 */
public record RepairResponse(UUID id,String description,Instant openedAt,Instant closedAt,BigDecimal costAmount){
    public static RepairResponse from(RepairEntity r){return new RepairResponse(r.getId(),r.getDescription(),r.getOpenedAt(),r.getClosedAt(),r.getCostAmount());}
}
