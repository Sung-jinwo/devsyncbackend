package com.devsync.project.api;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devsync.project.application.ProjectService;
import com.devsync.project.domain.MembershipRole;
import com.devsync.shared.security.CurrentUser;

@RestController
@RequestMapping("/api/v1/projects")
class ProjectController {

    private final ProjectService projects;
    private final CurrentUser currentUser;

    ProjectController(ProjectService projects, CurrentUser currentUser) {
        this.projects = projects;
        this.currentUser = currentUser;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProjectService.ProjectView create(Authentication authentication, @Valid @RequestBody CreateProjectRequest request) {
        return projects.create(currentUser.id(authentication), request.name(), request.description());
    }

    @GetMapping
    List<ProjectService.ProjectView> list(Authentication authentication) {
        return projects.list(currentUser.id(authentication));
    }

    @PostMapping("/{projectId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    ProjectService.MemberView addMember(
            Authentication authentication,
            @PathVariable UUID projectId,
            @Valid @RequestBody AddMemberRequest request) {
        return projects.addMember(currentUser.id(authentication), projectId, request.userId(), request.membershipRole());
    }

    @GetMapping("/{projectId}/members")
    List<ProjectService.MemberView> members(Authentication authentication, @PathVariable UUID projectId) {
        return projects.listMembers(currentUser.id(authentication), projectId);
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(Authentication authentication, @PathVariable UUID projectId, @PathVariable UUID userId) {
        projects.removeMember(currentUser.id(authentication), projectId, userId);
    }

    record CreateProjectRequest(
            @NotBlank @Size(max = 160) String name,
            @Size(max = 4000) String description) {
    }

    record AddMemberRequest(
            @NotNull UUID userId,
            @NotNull MembershipRole membershipRole) {
    }
}
