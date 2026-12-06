package com.devsync.task.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "duplicate_reviews")
public class DuplicateReviewEntity {

    @Id private UUID id;
    @Column(name = "project_id", nullable = false) private UUID projectId;
    @Column(name = "requested_by", nullable = false) private UUID requestedBy;
    @Column(name = "candidate_payload", nullable = false, columnDefinition = "text") private String candidatePayload;
    @Column(name = "confirmation_token", nullable = false, unique = true, length = 128) private String confirmationToken;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "confirmed_at") private Instant confirmedAt;
    @Column(name = "cancelled_at") private Instant cancelledAt;
    @Column(name = "created_task_id") private UUID createdTaskId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected DuplicateReviewEntity() {}

    public DuplicateReviewEntity(UUID projectId, UUID requestedBy, String candidatePayload, String confirmationToken) {
        this.id = UUID.randomUUID();
        this.projectId = projectId;
        this.requestedBy = requestedBy;
        this.candidatePayload = candidatePayload;
        this.confirmationToken = confirmationToken;
        this.expiresAt = Instant.now().plusSeconds(900);
        this.createdAt = Instant.now();
    }

    public UUID projectId() { return projectId; }
    public UUID requestedBy() { return requestedBy; }
    public String candidatePayload() { return candidatePayload; }
    public Instant expiresAt() { return expiresAt; }
    public boolean used() { return confirmedAt != null || cancelledAt != null; }

    public void confirm(UUID taskId) {
        this.confirmedAt = Instant.now();
        this.createdTaskId = taskId;
    }
}
