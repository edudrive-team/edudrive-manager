package com.edudrive.administration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** @Immutable : une trace ne se modifie pas. */
@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLogEntity {
  @Id private UUID id;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "actor_id")
  private UUID actorId;

  @Column(name = "actor_ip", length = 45)
  private String actorIp;

  @Column(nullable = false, length = 30)
  private String module;

  @Column(nullable = false, length = 50)
  private String action;

  @Column(name = "entity_type", length = 50)
  private String entityType;

  @Column(name = "entity_id", length = 50)
  private String entityId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "old_values")
  private Map<String, Object> oldValues;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "new_values")
  private Map<String, Object> newValues;

  protected AuditLogEntity() {}

  public AuditLogEntity(
      UUID id,
      Instant occurredAt,
      UUID actorId,
      String actorIp,
      String module,
      String action,
      String entityType,
      String entityId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    this.id = id;
    this.occurredAt = occurredAt;
    this.actorId = actorId;
    this.actorIp = actorIp;
    this.module = module;
    this.action = action;
    this.entityType = entityType;
    this.entityId = entityId;
    this.oldValues = oldValues;
    this.newValues = newValues;
  }
}
