package com.edudrive.communication.infrastructure.persistence.entity;

import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;

/** Conserve une alerte de communication et son état de traitement. */
@Entity @Table(name="communication_alert")
public class AlertEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="creator_id",nullable=false) private UUID creatorId;
    @Column(name="alert_type",nullable=false,length=24) private String alertType;
    @Column(name="lesson_reference") private UUID lessonReference;
    @Column(nullable=false,length=1200) private String details;
    @Column(nullable=false,length=20) private String status="OPEN";
    @Column(name="created_at",nullable=false) private Instant createdAt=Instant.now();
    @Column(name="resolved_at") private Instant resolvedAt;
    @Column(name="latitude") private Double latitude;
    @Column(name="longitude") private Double longitude;
    protected AlertEntity(){}
    public AlertEntity(UUID creatorId,String alertType,UUID lessonReference,String details,Double latitude,Double longitude){this.creatorId=creatorId;this.alertType=alertType;this.lessonReference=lessonReference;this.details=details;this.latitude=latitude;this.longitude=longitude;}
    public Double getLatitude(){return latitude;} public Double getLongitude(){return longitude;}
    public UUID getId(){return id;}public UUID getCreatorId(){return creatorId;}public String getAlertType(){return alertType;}
    public UUID getLessonReference(){return lessonReference;}public String getDetails(){return details;}public String getStatus(){return status;}
    public Instant getCreatedAt(){return createdAt;}public Instant getResolvedAt(){return resolvedAt;}
    public void acknowledge(){if("OPEN".equals(status))status="ACKNOWLEDGED";}
    public void resolve(){if(!"RESOLVED".equals(status)){status="RESOLVED";resolvedAt=Instant.now();}}
}
