package com.devsync.project.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserDirectory;
import com.devsync.project.domain.MembershipRole;
import com.devsync.project.domain.ProjectDirectory;
import com.devsync.project.domain.ProjectEntity;
import com.devsync.project.domain.ProjectMemberEntity;
import com.devsync.project.persistence.ProjectMemberRepository;
import com.devsync.project.persistence.ProjectRepository;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Service
public class ProjectService implements ProjectDirectory {

    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserDirectory users;
    private final ProjectAccessPolicy access;

    ProjectService(
            ProjectRepository projects,
            ProjectMemberRepository members,
            UserDirectory users,
            ProjectAccessPolicy access) {
        this.projects = projects;
        this.members = members;
        this.users = users;
        this.access = access;
    }

    @Transactional
    public ProjectView create(UUID actorId, String name, String description) {
        Role role = users.roleOf(actorId);
        if (role != Role.LEAD && role != Role.ADMIN) {
            throw new ApiException(ErrorCode.PROJECT_CREATION_FORBIDDEN);
        }
        ProjectEntity project = projects.save(new ProjectEntity(name.strip(), stripNullable(description), actorId));
        members.save(new ProjectMemberEntity(project.id(), actorId, MembershipRole.LEAD));
        return ProjectView.from(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectView> list(UUID actorId) {
        List<ProjectEntity> visible;
        if (users.roleOf(actorId) == Role.ADMIN) {
            visible = projects.findAllByOrderByCreatedAtDesc();
        } else {
            List<UUID> ids = members.findAllByUserId(actorId).stream().map(ProjectMemberEntity::projectId).toList();
            visible = ids.isEmpty() ? List.of() : projects.findAllByIdInOrderByCreatedAtDesc(ids);
        }
        return visible.stream().map(ProjectView::from).toList();
    }

    @Transactional
    public MemberView addMember(UUID actorId, UUID projectId, UUID userId, MembershipRole membershipRole) {
        access.requireLead(projectId, actorId);
        requireProject(projectId);
        if (!users.exists(userId)) {
            throw new ApiException(ErrorCode.USER_NOT_FOUND);
        }
        if (members.existsByProjectIdAndUserId(projectId, userId)) {
            throw new ApiException(ErrorCode.MEMBERSHIP_ALREADY_EXISTS);
        }
        return MemberView.from(members.save(new ProjectMemberEntity(projectId, userId, membershipRole)));
    }

    @Transactional(readOnly = true)
    public List<MemberView> listMembers(UUID actorId, UUID projectId) {
        access.requireMember(projectId, actorId);
        requireProject(projectId);
        return members.findAllByProjectIdOrderByJoinedAt(projectId).stream().map(MemberView::from).toList();
    }

    @Transactional
    public void removeMember(UUID actorId, UUID projectId, UUID userId) {
        access.requireLead(projectId, actorId);
        requireProject(projectId);
        ProjectMemberEntity member = members.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBERSHIP_NOT_FOUND));
        if (member.membershipRole() == MembershipRole.LEAD
                && members.countByProjectIdAndMembershipRole(projectId, MembershipRole.LEAD) == 1) {
            throw new ApiException(ErrorCode.LAST_PROJECT_LEAD);
        }
        members.delete(member);
    }

    @Transactional(readOnly = true)
    public ProjectView requireVisible(UUID actorId, UUID projectId) {
        access.requireMember(projectId, actorId);
        return ProjectView.from(requireProject(projectId));
    }

    private ProjectEntity requireProject(UUID projectId) {
        return projects.findById(projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
    }

    @Override
    public boolean exists(UUID projectId) {
        return projects.existsById(projectId);
    }

    private String stripNullable(String value) {
        return value == null ? null : value.strip();
    }

    public record ProjectView(UUID id, String name, String description, boolean archived, Instant createdAt) {
        static ProjectView from(ProjectEntity project) {
            return new ProjectView(project.id(), project.name(), project.description(), project.archived(), project.createdAt());
        }
    }

    public record MemberView(UUID id, UUID userId, MembershipRole membershipRole, Instant joinedAt) {
        static MemberView from(ProjectMemberEntity member) {
            return new MemberView(member.id(), member.userId(), member.membershipRole(), member.joinedAt());
        }
    }
}
