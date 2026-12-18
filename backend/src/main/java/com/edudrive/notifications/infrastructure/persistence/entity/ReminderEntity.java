package com.edudrive.notifications.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
@Entity @Table(name="lesson_reminder",uniqueConstraints=@UniqueConstraint(name="uk_reminder_generation",columnNames={"lesson_id","offset_hours","generation"}))
/**
 * JPA persistence model for the notifications module. Its fields map to stored database data.
 */
public class ReminderEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="lesson_id",nullable=false) private UUID lessonId;
    @Column(name="recipient_id",nullable=false) private UUID recipientId;
    @Column(name="lesson_starts_at",nullable=false) private Instant lessonStartsAt;
    @Column(name="offset_hours",nullable=false) private int offsetHours;
    @Column(nullable=false) private long generation;
    @Column(name="scheduled_at",nullable=false) private Instant scheduledAt;
    @Column(nullable=false,length=16) private String status="PENDING";
    protected ReminderEntity(){}
    public ReminderEntity(UUID lesson,UUID recipient,Instant start,int hours,long generation){lessonId=lesson;recipientId=recipient;lessonStartsAt=start;offsetHours=hours;this.generation=generation;scheduledAt=start.minusSeconds(hours*3600L);}
    public UUID getId(){return id;} public UUID getLessonId(){return lessonId;} public UUID getRecipientId(){return recipientId;}
    public Instant getLessonStartsAt(){return lessonStartsAt;} public int getOffsetHours(){return offsetHours;} public long getGeneration(){return generation;}
    public Instant getScheduledAt(){return scheduledAt;} public boolean isPending(){return "PENDING".equals(status);}
    public void cancel(){if(isPending())status="CANCELLED";} public void sent(){status="SENT";}
}
