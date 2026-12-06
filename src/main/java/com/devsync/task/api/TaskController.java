package com.devsync.task.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devsync.shared.security.CurrentUser;
import com.devsync.task.application.DuplicateTaskService;
import com.devsync.task.application.TaskService;
import com.devsync.task.domain.TaskPriority;
import com.devsync.task.domain.TaskStatus;
import com.devsync.task.domain.TaskType;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/tasks")
class TaskController {

    private final TaskService tasks;
    private final DuplicateTaskService duplicateTasks;
    private final CurrentUser currentUser;

    TaskController(TaskService tasks, DuplicateTaskService duplicateTasks, CurrentUser currentUser) {
        this.tasks = tasks; this.duplicateTasks = duplicateTasks; this.currentUser = currentUser;
    }

    @PostMapping
    ResponseEntity<Object> create(Authentication authentication, @PathVariable UUID projectId,
            @Valid @RequestBody CreateTaskRequest request) {
        DuplicateTaskService.CreationResult result = duplicateTasks.createOrWarn(
                currentUser.id(authentication), projectId, request.command());
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @PostMapping("/duplicate-reviews/{token}/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    TaskService.TaskView confirmDuplicate(Authentication authentication, @PathVariable UUID projectId,
            @PathVariable String token) {
        return duplicateTasks.confirm(currentUser.id(authentication), projectId, token);
    }

    @GetMapping
    List<TaskService.TaskView> list(Authentication authentication, @PathVariable UUID projectId) {
        return tasks.list(currentUser.id(authentication), projectId);
    }

    @PatchMapping("/{taskId}/status")
    TaskService.TaskView status(Authentication authentication, @PathVariable UUID projectId,
            @PathVariable UUID taskId, @Valid @RequestBody StatusRequest request) {
        return tasks.changeStatus(currentUser.id(authentication), projectId, taskId, request.status());
    }

    @PostMapping("/{taskId}/block")
    TaskService.TaskView block(Authentication authentication, @PathVariable UUID projectId,
            @PathVariable UUID taskId, @Valid @RequestBody BlockRequest request) {
        return tasks.block(currentUser.id(authentication), projectId, taskId, request.reason(), request.supportUserId());
    }

    @PostMapping("/{taskId}/resolve-block")
    TaskService.TaskView resolve(Authentication authentication, @PathVariable UUID projectId,
            @PathVariable UUID taskId, @Valid @RequestBody ResolveBlockRequest request) {
        return tasks.resolveBlock(currentUser.id(authentication), projectId, taskId, request.solution());
    }

    @GetMapping("/{taskId}/activities")
    List<TaskService.ActivityView> activities(Authentication authentication, @PathVariable UUID projectId,
            @PathVariable UUID taskId) {
        return tasks.activities(currentUser.id(authentication), projectId, taskId);
    }

    record CreateTaskRequest(@NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String description, @NotNull TaskType taskType,
            @NotBlank @Size(max = 10000) String acceptanceCriteria, @NotNull TaskPriority priority,
            UUID assigneeId, LocalDate dueDate, @Size(max = 500) String repositoryUrl,
            @Size(max = 500) String pullRequestUrl, List<UUID> dependencyIds) {
        TaskService.TaskCommand command() {
            return new TaskService.TaskCommand(title, description, taskType, acceptanceCriteria, priority,
                    assigneeId, dueDate, repositoryUrl, pullRequestUrl, dependencyIds);
        }
    }

    record StatusRequest(@NotNull TaskStatus status) {}
    record BlockRequest(@NotBlank @Size(max = 5000) String reason, UUID supportUserId) {}
    record ResolveBlockRequest(@NotBlank @Size(max = 5000) String solution) {}
}
