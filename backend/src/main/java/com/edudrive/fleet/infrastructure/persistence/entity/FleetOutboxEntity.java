package com.edudrive.fleet.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the fleet module. Its fields map to stored database data.
 */
@Entity
@Table(name = "fleet_outbox")
public class FleetOutboxEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(name = "event_type", nullable = false, length = 80) private String eventType;
    @Column(name = "aggregate_id", nullable = false) private UUID aggregateId;
    @Column(name = "payload", nullable = false, columnDefinition = "text") private String payload;
    @Column(name = "occurred_at", nullable = false) private Instant occurredAt;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "attempt_count", nullable = false) private int attemptCount;
    @Column(name = "next_attempt_at", nullable = false) private Instant nextAttemptAt;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 120) private String idempotencyKey;
    protected FleetOutboxEntity() {}
    public FleetOutboxEntity(String type, UUID aggregateId, String payload, Instant at, String key) {
        this.eventType = type; this.aggregateId = aggregateId; this.payload = payload; this.occurredAt = at; this.nextAttemptAt = at; this.idempotencyKey = key;
    }
    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getPayload() { return payload; }
    public Instant getOccurredAt() { return occurredAt; }
    public int getAttemptCount() { return attemptCount; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void published(Instant at) { publishedAt = at; }
    public void failed(Instant retryAt) { attemptCount++; nextAttemptAt = retryAt; }
}
