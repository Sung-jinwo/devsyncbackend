package com.devsync.task.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "tasks")
public class TaskEntity {

    @Id private UUID id;
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(nullable = false, length = 200) private String title;
    @Column(nullable = false, columnDefinition = "text") private String description;
    @Enumerated(EnumType.STRING) @Column(name = "task_type", nullable = false, length = 24) private TaskType taskType;
    @Column(name = "acceptance_criteria", nullable = false, columnDefinition = "text") private String acceptanceCriteria;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private TaskPriority priority;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private TaskStatus status;
    @Column(name = "assignee_id") private UUID assigneeId;
    @Column(name = "due_date") private LocalDate dueDate;
    @Column(name = "repository_url", length = 500) private String repositoryUrl;
    @Column(name = "pull_request_url", length = 500) private String pullRequestUrl;
    @Column(name = "created_by", nullable = false) private UUID createdBy;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected TaskEntity() {}

    public TaskEntity(UUID projectId, String title, String description, TaskType taskType,
            String acceptanceCriteria, TaskPriority priority, UUID assigneeId, LocalDate dueDate,
            String repositoryUrl, String pullRequestUrl, UUID createdBy) {
        this.id = UUID.randomUUID();
        this.projectId = projectId;
        this.title = title;
        this.description = description;
        this.taskType = taskType;
        this.acceptanceCriteria = acceptanceCriteria;
        this.priority = priority;
        this.status = TaskStatus.PENDING;
        this.assigneeId = assigneeId;
        this.dueDate = dueDate;
        this.repositoryUrl = repositoryUrl;
        this.pullRequestUrl = pullRequestUrl;
        this.createdBy = createdBy;
    }

    @PrePersist void onCreate() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }

    public UUID id() { return id; }
    public UUID projectId() { return projectId; }
    public String title() { return title; }
    public String description() { return description; }
    public TaskType taskType() { return taskType; }
    public String acceptanceCriteria() { return acceptanceCriteria; }
    public TaskPriority priority() { return priority; }
    public TaskStatus status() { return status; }
    public UUID assigneeId() { return assigneeId; }
    public LocalDate dueDate() { return dueDate; }
    public String repositoryUrl() { return repositoryUrl; }
    public String pullRequestUrl() { return pullRequestUrl; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public void changeStatus(TaskStatus next) { status = next; }
}
