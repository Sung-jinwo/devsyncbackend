package com.devsync.task.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "task_activities")
public class TaskActivityEntity {
    @Id private UUID id;
    @Column(name = "task_id", nullable = false) private UUID taskId;
    @Column(name = "actor_id", nullable = false) private UUID actorId;
    @Column(name = "activity_type", nullable = false, length = 32) private String activityType;
    @Column(columnDefinition = "text") private String details;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected TaskActivityEntity() {}
    public TaskActivityEntity(UUID taskId, UUID actorId, String activityType, String details) {
        this.id = UUID.randomUUID(); this.taskId = taskId; this.actorId = actorId;
        this.activityType = activityType; this.details = details;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID id() { return id; }
    public UUID actorId() { return actorId; }
    public String activityType() { return activityType; }
    public String details() { return details; }
    public Instant createdAt() { return createdAt; }
}
