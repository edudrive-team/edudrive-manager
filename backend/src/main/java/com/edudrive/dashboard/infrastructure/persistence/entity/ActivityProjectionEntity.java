package com.edudrive.dashboard.infrastructure.persistence.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;import org.hibernate.annotations.JdbcTypeCode;import org.hibernate.type.SqlTypes;
import java.time.Instant;

/**
 * JPA persistence model for the dashboard module. Its fields map to stored database data.
 */
@Entity @Table(name="activity_projection")
public class ActivityProjectionEntity {
    @Id @Column(name="projection_key",length=100) private String projectionKey;
    @Column(name="generated_at",nullable=false) private Instant generatedAt;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable=false,columnDefinition="jsonb") private JsonNode payload;
    protected ActivityProjectionEntity(){}
    public ActivityProjectionEntity(String key,Instant generatedAt,JsonNode payload){this.projectionKey=key;this.generatedAt=generatedAt;this.payload=payload;}
}
