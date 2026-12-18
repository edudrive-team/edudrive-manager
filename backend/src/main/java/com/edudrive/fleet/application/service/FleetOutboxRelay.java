package com.edudrive.fleet.application.service;

import com.edudrive.fleet.infrastructure.persistence.entity.FleetOutboxEntity;
import com.edudrive.fleet.infrastructure.persistence.repository.FleetOutboxJpaRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Component of the fleet module. This type keeps its responsibility within the package layer indicated by its location.
 */
@Component
public class FleetOutboxRelay {
    private final FleetOutboxJpaRepository outbox;private final ObjectMapper json;private final ApplicationEventPublisher events;
    public FleetOutboxRelay(FleetOutboxJpaRepository outbox,ObjectMapper json,ApplicationEventPublisher events){this.outbox=outbox;this.json=json;this.events=events;}
    @Scheduled(fixedDelayString="${edudrive.fleet.outbox-delay-ms:2000}")
    /** Claims due outbox rows, publishes supported fleet events, and schedules a retry if publication fails. */
    @Transactional
    public void relay(){
        List<FleetOutboxEntity> due=outbox.findDue(Instant.now());
        for(FleetOutboxEntity row:due){
            try{
                if("fleet.vehicle.unavailable".equals(row.getEventType())){
                    JsonNode p=json.readTree(row.getPayload());
                    events.publishEvent(new FleetVehicleUnavailableEvent(row.getId(),row.getAggregateId(),
                            UUID.fromString(p.path("incidentId").asText()),parseUuid(p.path("reportedBy").asText()),
                            parseUuid(p.path("lessonReference").asText()),p.path("registration").asText(),
                            "Incident de flotte",row.getOccurredAt(),row.getIdempotencyKey()));
                }else if("fleet.incident.resolved".equals(row.getEventType())){
                    JsonNode p=json.readTree(row.getPayload());
                    events.publishEvent(new FleetIncidentResolvedEvent(row.getId(),row.getAggregateId(),
                            UUID.fromString(p.path("incidentId").asText()),p.path("registration").asText(),
                            p.path("status").asText(),row.getOccurredAt(),row.getIdempotencyKey()));
                }
                row.published(Instant.now());
            }catch(Exception error){
                int next=row.getAttemptCount()+1;long delay=Math.min(3600L,15L*(1L<<Math.min(next,8)));
                row.failed(Instant.now().plusSeconds(delay));
            }
        }
    }
    private UUID parseUuid(String value){try{return value==null||value.isBlank()?null:UUID.fromString(value);}catch(IllegalArgumentException ignored){return null;}}
}
