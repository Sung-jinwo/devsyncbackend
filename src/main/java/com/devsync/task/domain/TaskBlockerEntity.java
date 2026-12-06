package com.devsync.task.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "task_blockers")
public class TaskBlockerEntity {
    @Id private UUID id;
    @Column(name = "task_id", nullable = false) private UUID taskId;
    @Column(nullable = false, columnDefinition = "text") private String reason;
    @Column(name = "support_user_id") private UUID supportUserId;
    @Column(name = "blocked_by", nullable = false) private UUID blockedBy;
    @Column(name = "blocked_at", nullable = false) private Instant blockedAt;
    @Column(columnDefinition = "text") private String resolution;
    @Column(name = "resolved_by") private UUID resolvedBy;
    @Column(name = "resolved_at") private Instant resolvedAt;

    protected TaskBlockerEntity() {}
    public TaskBlockerEntity(UUID taskId, String reason, UUID supportUserId, UUID blockedBy) {
        this.id = UUID.randomUUID(); this.taskId = taskId; this.reason = reason;
        this.supportUserId = supportUserId; this.blockedBy = blockedBy;
    }
    @PrePersist void onCreate() { blockedAt = Instant.now(); }
    public void resolve(String solution, UUID actorId) {
        this.resolution = solution; this.resolvedBy = actorId; this.resolvedAt = Instant.now();
    }
}
