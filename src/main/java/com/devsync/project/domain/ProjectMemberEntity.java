package com.devsync.project.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "project_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_project_members_project_user", columnNames = {"project_id", "user_id"}))
public class ProjectMemberEntity {

    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "membership_role", nullable = false, length = 24)
    private MembershipRole membershipRole;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    protected ProjectMemberEntity() {
    }

    public ProjectMemberEntity(UUID projectId, UUID userId, MembershipRole membershipRole) {
        this.id = UUID.randomUUID();
        this.projectId = projectId;
        this.userId = userId;
        this.membershipRole = membershipRole;
    }

    @PrePersist
    void onCreate() {
        this.joinedAt = Instant.now();
    }

    public UUID id() {
        return id;
    }

    public UUID projectId() {
        return projectId;
    }

    public UUID userId() {
        return userId;
    }

    public MembershipRole membershipRole() {
        return membershipRole;
    }

    public Instant joinedAt() {
        return joinedAt;
    }
}
