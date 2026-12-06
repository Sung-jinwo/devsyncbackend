package com.devsync.task.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "task_dependencies")
public class TaskDependencyEntity {
    @Id private UUID id;
    @Column(name = "task_id", nullable = false) private UUID taskId;
    @Column(name = "depends_on_task_id", nullable = false) private UUID dependsOnTaskId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected TaskDependencyEntity() {}
    public TaskDependencyEntity(UUID taskId, UUID dependsOnTaskId) {
        this.id = UUID.randomUUID(); this.taskId = taskId; this.dependsOnTaskId = dependsOnTaskId;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); }
    public UUID dependsOnTaskId() { return dependsOnTaskId; }
}
