package com.devsync.daily.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "daily_updates")
public class DailyUpdateEntity {
    @Id private UUID id;
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "update_date", nullable = false) private LocalDate updateDate;
    @Column(name = "completed_work", nullable = false, columnDefinition = "text") private String completedWork;
    @Column(name = "planned_work", nullable = false, columnDefinition = "text") private String plannedWork;
    @Column(columnDefinition = "text") private String blockers;
    @Column(name = "support_needed", columnDefinition = "text") private String supportNeeded;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected DailyUpdateEntity() {}
    public DailyUpdateEntity(UUID projectId, UUID userId, LocalDate date, String completed, String planned, String blockers, String support) {
        this.id = UUID.randomUUID(); this.projectId = projectId; this.userId = userId; this.updateDate = date;
        this.completedWork = completed.strip(); this.plannedWork = planned.strip(); this.blockers = strip(blockers);
        this.supportNeeded = strip(support); this.createdAt = Instant.now(); this.updatedAt = createdAt;
    }
    private String strip(String value) { return value == null || value.isBlank() ? null : value.strip(); }
    public UUID id() { return id; } public UUID projectId() { return projectId; } public UUID userId() { return userId; }
    public LocalDate updateDate() { return updateDate; } public String completedWork() { return completedWork; }
    public String plannedWork() { return plannedWork; } public String blockers() { return blockers; }
    public String supportNeeded() { return supportNeeded; } public Instant createdAt() { return createdAt; }
}
