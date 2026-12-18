package com.edudrive.communication.infrastructure.persistence.entity;

import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;

/**
 * JPA persistence model for the communication module. Its fields map to stored database data.
 */
@Entity @Table(name="communication_feedback")
public class FeedbackEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="author_id",nullable=false) private UUID authorId;
    @Column(name="target_id",nullable=false) private UUID targetId;
    @Column(name="lesson_reference") private UUID lessonReference;
    @Column(nullable=false) private int rating;
    @Column(length=2000) private String comment;
    @Column(name="created_at",nullable=false) private Instant createdAt=Instant.now();
    protected FeedbackEntity(){}
    public FeedbackEntity(UUID author,UUID target,UUID lesson,int rating,String comment){authorId=author;targetId=target;lessonReference=lesson;this.rating=rating;this.comment=comment;}
    public UUID getId(){return id;}public UUID getAuthorId(){return authorId;}public UUID getTargetId(){return targetId;}
    public UUID getLessonReference(){return lessonReference;}public int getRating(){return rating;}public String getComment(){return comment;}public Instant getCreatedAt(){return createdAt;}
}
