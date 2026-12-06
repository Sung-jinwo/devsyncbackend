package com.devsync.project.application;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.devsync.identity.domain.Role;
import com.devsync.identity.domain.UserDirectory;
import com.devsync.project.domain.MembershipRole;
import com.devsync.project.persistence.ProjectMemberRepository;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Component
public class ProjectAccessPolicy {

    private final ProjectMemberRepository members;
    private final UserDirectory users;

    public ProjectAccessPolicy(ProjectMemberRepository members, UserDirectory users) {
        this.members = members;
        this.users = users;
    }

    public void requireMember(UUID projectId, UUID userId) {
        if (users.roleOf(userId) == Role.ADMIN) {
            return;
        }
        if (!members.existsByProjectIdAndUserId(projectId, userId)) {
            throw denied();
        }
    }

    public void requireLead(UUID projectId, UUID userId) {
        if (users.roleOf(userId) == Role.ADMIN) {
            return;
        }
        boolean lead = members.findByProjectIdAndUserId(projectId, userId)
                .map(member -> member.membershipRole() == MembershipRole.LEAD)
                .orElse(false);
        if (!lead) {
            throw denied();
        }
    }

    public boolean isMember(UUID projectId, UUID userId) {
        return users.roleOf(userId) == Role.ADMIN || members.existsByProjectIdAndUserId(projectId, userId);
    }

    public boolean isLead(UUID projectId, UUID userId) {
        if (users.roleOf(userId) == Role.ADMIN) {
            return true;
        }
        return members.findByProjectIdAndUserId(projectId, userId)
                .map(member -> member.membershipRole() == MembershipRole.LEAD)
                .orElse(false);
    }

    private ApiException denied() {
        return new ApiException(ErrorCode.PROJECT_ACCESS_DENIED);
    }
}
